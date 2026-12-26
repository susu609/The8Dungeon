/*
 * MCreator procedure blocks on this page: shapes from mc-data.js, code
 * from their templates, turned into Forge 1.20.1 Java at generate time.
 *
 * Template syntax kept from MCreator (only the simple part):
 *   ${input$name}             value input as Java
 *   ${opt.toInt(input$name)}  ...cast to int (also toFloat, toDouble)
 *   ${field$name}             field value (also ${field$name!"DEFAULT"} and
 *                             ${field$name?replace("A", "B")})
 *   <@head>...</@head>, <@tail>...</@tail>  kept as plain text
 * Procedure dependencies (entity, world, x, y, z) are local variables the
 * handler declares when a block uses them; see generator.js.
 */
(function (root) {
  const node = typeof module !== 'undefined';
  const ROWS = node ? require('./mc-data.js') : root.MC_BLOCK_ROWS;
  const IMPORTS = node ? require('./imports-data.js') : root.MC_IMPORTS;

  const DEPS = ['entity', 'world', 'x', 'y', 'z'];
  // A small FreeMarker subset -> JS: ${expr}, <#if>/<#elseif>/<#else>,
  // <#assign>, <@addTemplate>. Anything else throws, so the block stays manual.
  function expr(e, vars) {
    const strs = [];
    e = e.replace(/"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'/g, (m) => {
      strs.push(m[0] === "'" ? JSON.stringify(m.slice(1, -1)) : m);
      return '\u0007' + (strs.length - 1) + '\u0007';
    });
    const S = '\u0007\\d+\u0007';
    e = e
      .replace(/\binput\$(\w+)/g, 'c.I("$1")')
      .replace(/\bfield\$(\w+)/g, 'c.F("$1")')
      .replace(/\bgenerator\.map\(/g, 'c.map(')
      .replace(/\bopt\.to(Int|Float|Double)\(/g, (_, t) => 'c.cast("' + t.toLowerCase() + '",')
      .replace(/\bopt\.removeParentheses\(/g, 'c.FN["opt.removeParentheses"](')
      .replace(/\b(toBlockPos|toResourceLocation|mapped\w+)\(/g, 'c.FN.$1(')
      .replace(/\bw\.hasElementsOfType\([^)]*\)/g, 'false')
      .replace(/\bJavaModName\b/g, '"Susu609Mod"')
      .replace(/(?<!["$\w])modid\b(?!")/g, '"susu609"')
      .replace(/\bcbi\b/g, 'c.cbi');
    // default after a call or group: (...)!"d" -> D((...),"d")
    for (let i; (i = e.search(new RegExp('\\)!(' + S + '|\\d+)'))) >= 0;) {
      let depth = 0, j = i;
      for (; j >= 0; j--) {
        if (e[j] === ')') depth++;
        else if (e[j] === '(' && --depth === 0) break;
      }
      while (j > 0 && /[\w.$]/.test(e[j - 1])) j--;
      const tail = e.slice(i + 2).match(new RegExp('^(' + S + '|\\d+)'))[0];
      e = e.slice(0, j) + 'D(' + e.slice(j, i + 1) + ',' + tail + ')' + e.slice(i + 2 + tail.length);
    }
    e = e.replace(/(c\.[IF]\("\w+"\))!(\d+)/g, 'D($1,"$2")');
        // default operator: x!"d" / x!'d' / x!
    e = e.replace(new RegExp('(c\\.[IF]\\("\\w+"\\)|[A-Za-z_]\\w*)!(' + S + ')', 'g'), 'D($1,$2)');
    e = e.replace(/(c\.[IF]\("\w+"\)|[A-Za-z_]\w*)!(?![=\u0007])/g, 'D($1,"")')
      .replace(/(c\.[IF]\("\w+"\)|\))\?\?/g, '$1!=null')
      .replace(/\?has_content/g, '!=null')
      .replace(/\?substring\(/g, '.substring(')
      .replace(/\bw\.getUUID\(/g, 'c.uuid(')
      .replace(/\b(toArmorSlot|toAxis)\(/g, 'c.FN.$1(');
    e = e.replace(/\?lower_case/g, '.toLowerCase()').replace(/\?upper_case/g, '.toUpperCase()')
      .replace(/\?trim/g, '.trim()').replace(/\?replace\(/g, '.replaceAll(')
      .replace(/\?starts_with\(/g, '.startsWith(').replace(/\?ends_with\(/g, '.endsWith(')
      .replace(/\?contains\(/g, '.includes(');
    if (/[?#@$]|\bw\.|\bgenerator\./.test(e)) throw new Error('unsupported: ' + e);
    // bare names left are <#assign> variables
    e = e.replace(/(^|[^.\w"])([A-Za-z_]\w*)\b(?!\s*\()/g, (m, p, n) =>
      ['c', 'D', 'true', 'false', 'null'].includes(n) ? m
        : vars.has(n) ? p + 'V.' + n : (() => { throw new Error('unknown ' + n); })());
    return e.replace(/\u0007(\d+)\u0007/g, (_, i) => strs[+i]);
  }
  function compile(t) {
    const vars = new Set();
    let js = '';
    // The blocks inside go at the indent their placeholder has.
    t = t.replace(/\t/g, '    ').replace(/^( *)\$\{statement\$(\w+)\} *\n/gm,
      (_, w, n) => '${c.ST("' + n + '", ' + w.length + ')}');
    // Fixed text goes through c.L, which keeps local names apart.
    const fixed = (s) => /\b_[A-Za-z]|iterator|return;/.test(s)
      ? 'c.L(' + JSON.stringify(s) + ')' : JSON.stringify(s);
    const re = /<#--[\s\S]*?-->|<#include "[^"]*">|<\/?@(?:head|tail)>|<@addTemplate file="([^"]+)"\/>|<#if ([^>]*)>|<#elseif ([^>]*)>|<#else>|<\/#if>|<#assign (\w+)\s*=\s*([^>]*?)\s*\/?>|\$\{((?:[^{}"]|"[^"]*")*)\}|<[#@\/][#@]?\w/g;
    let last = 0, m;
    while ((m = re.exec(t))) {
      js += 'o+=' + fixed(t.slice(last, m.index)) + ';';
      last = re.lastIndex;
      const k = m[0];
      if (m[1]) js += 'c.helper(' + JSON.stringify(m[1]) + ');';
      else if (m[2] !== undefined) js += 'if(T(' + expr(m[2], vars) + ')){';
      else if (m[3] !== undefined) js += '}else if(T(' + expr(m[3], vars) + ')){';
      else if (k === '<#else>') js += '}else{';
      else if (k === '</#if>') js += '}';
      else if (m[4]) { vars.add(m[4]); js += 'V.' + m[4] + '=' + expr(m[5], vars) + ';'; }
      else if (m[6] !== undefined) {
        const f = /^\s*field\$(\w+)\s*$/.exec(m[6]);
        // A space after "/", or an input's type tag would turn it into a comment.
        js += 'o+=(/(^|[^*])\\/\\u0006?$/.test(o)?" ":"")+' + (f ? 'c.FM("' + f[1] + '",S(c.F("' + f[1] + '")))' : 'S(' + expr(m[6], vars) + ')') + ';';
      } else if (/^<[#@\/]/.test(k) && !/^<#--|^<#include|^<\/?@(head|tail)/.test(k)) {
        throw new Error('unsupported directive ' + k);
      }
    }
    js += 'o+=' + fixed(t.slice(last)) + ';return o;';
    return new Function('c', 'const V={};let o="";' +
      'const S=(v)=>v===undefined||v===null?"":String(v);const T=(v)=>!!v&&v!=="false";' +
      'const D=(v,d)=>v===undefined||v===null||v===""?d:v;' + js);
  }

  const HELPER = /<@addTemplate file="([^"]+)"\/>/g;
  const NUM = /^-?\d+(\.\d+)?$/;

  // Small value blocks MCreator's toolbox_init uses.
  const CORE = [
    { type: 'entity_from_deps', message0: 'Event/target entity',
      output: 'Entity', colour: 195 },
    { type: 'coord_x', message0: 'x', output: 'Number', colour: 230 },
    { type: 'coord_y', message0: 'y', output: 'Number', colour: 230 },
    { type: 'coord_z', message0: 'z', output: 'Number', colour: 230 },
    { type: 'source_entity_from_deps', message0: 'Source entity of the damage',
      output: 'Entity', colour: 195, tooltip: 'Who caused the damage. Only in living damage and death events.' },
    { type: 'immediate_source_entity_from_deps', message0: 'Immediate source entity of the damage',
      output: 'Entity', colour: 195, tooltip: 'What hit, e.g. the arrow. Only in living damage and death events.' },
    { type: 'entity_iterator', message0: 'Entity iterator', output: 'Entity', colour: 195,
      tooltip: 'The current entity. Only inside a "for each entity" block.' },
    { type: 'entity_none', message0: 'No entity', output: 'Entity', colour: 195 },
    { type: 'damagesource_from_deps', message0: 'Provided damage source',
      output: 'DamageSource', colour: 320, tooltip: 'Only in living damage and death events.' },
    { type: 'direction_from_deps', message0: 'Provided direction', output: 'Direction',
      colour: 20, tooltip: 'The clicked face. Only in player interact events.' },
    { type: 'direction_unspecified', message0: 'No direction', output: 'Null', colour: 20 },
    { type: 'direction_constant', message0: '%1', output: 'Direction', colour: 20,
      args0: [{ type: 'field_dropdown', name: 'direction',
        options: ['DOWN', 'UP', 'NORTH', 'SOUTH', 'WEST', 'EAST'].map((d) => [d, d]) }] },
  ];

  // Events whose object carries a damage source / a clicked face.
  const SOURCE_EVENTS = /^Living(Attack|Damage|Death|Drops|Hurt)Event$/;
  const FACE_EVENTS = /^PlayerInteractEvent/;

  // Item and block pickers: a registry name, checked against the 1.20.1 list.
  function definePickers(Blockly, java, ORDER) {
    const pick = (type, label, lists, dflt) => {
      const find = (text) => {
        const id = text.trim().toLowerCase().replace(/^minecraft:|^(blocks|items)\./, '')
          .replace(/[ -]+/g, '_');
        const hit = lists.find((l) => ROWS.ids[l].includes(id));
        return hit ? { id, code: hit + '.' + id.toUpperCase() } : null;
      };
      Blockly.Blocks[type] = {
        init() {
          this.appendDummyInput().appendField(label).appendField(
            // Unknown names are refused, so the field keeps the last good one.
            new Blockly.FieldTextInput(dflt, (v) => v ? find(v)?.id ?? null : dflt), 'value');
          this.setOutput(true, type === 'mcitem_all' ? 'MCItem' : ['MCItem', 'MCItemBlock']);
          this.setColour(type === 'mcitem_all' ? 350 : 60);
          this.setTooltip('Type a vanilla name, e.g. ' + dflt + '. Unknown names are not accepted.');
        },
      };
      java.forBlock[type] = (b, gen) => {
        const code = find(b.getFieldValue('value') || dflt).code;
        gen.imports_.add(code.startsWith('Items') ? 'net.minecraft.world.item.Items'
          : 'net.minecraft.world.level.block.Blocks');
        return [gen.field_(b, 'value', code), ORDER];
      };
    };
    pick('mcitem_all', 'item', ['Items', 'Blocks'], 'diamond');
    pick('mcitem_allblocks', 'block', ['Blocks'], 'stone');
  }

  function install(Blockly, java) {
    // A player cannot be made with "new", so it is no choice for that block.
    const create = ROWS.find((r) => r.type === 'mc_entity_create').def.args0[0];
    create.options = create.options.filter(([, v]) => !/^(Server)?Player$/.test(ROWS.maps.entities[v]?.[0]));
    Blockly.common.defineBlocksWithJsonArray(CORE.concat(ROWS.map((r) => r.def)));
    const ORDER = 0;

    const dep = (type, name) => {
      java.forBlock[type] = (b, gen) => {
        if (!gen.depsAvail_.has(name)) return [missing(b, gen, 'this event has no ' + name), ORDER];
        gen.depsUsed_.add(name);
        return [name, ORDER];
      };
    };
    dep('entity_from_deps', 'entity');
    for (const c of ['x', 'y', 'z']) dep('coord_' + c, c);
    definePickers(Blockly, java, ORDER);
    const typed = (type, cls, code) => {
      java.forBlock[type] = (b, gen) => {
        gen.imports_.add(cls);
        const name = cls.split('.').pop();
        const c = code(b, gen);
        return [c || '/* not available here */ ((' + name + ') null)', ORDER];
      };
    };
    const ENTITY = 'net.minecraft.world.entity.Entity';
    const DIRECTION = 'net.minecraft.core.Direction';
    const has = (gen, re) => gen.event_ && re.test(gen.event_.type);
    typed('source_entity_from_deps', ENTITY,
      (b, g) => has(g, SOURCE_EVENTS) && 'event.getSource().getEntity()');
    typed('immediate_source_entity_from_deps', ENTITY,
      (b, g) => has(g, SOURCE_EVENTS) && 'event.getSource().getDirectEntity()');
    typed('damagesource_from_deps', 'net.minecraft.world.damagesource.DamageSource',
      (b, g) => has(g, SOURCE_EVENTS) && 'event.getSource()');
    typed('direction_from_deps', DIRECTION, (b, g) => has(g, FACE_EVENTS) && 'event.getFace()');
    typed('direction_constant', DIRECTION,
      (b) => 'Direction.' + b.getFieldValue('direction'));
    java.forBlock['direction_unspecified'] = () => ['null', ORDER];
    java.forBlock['entity_none'] = (b, gen) => [nothing(gen, ['Entity']), ORDER];
    // The current element of the nearest loop of that kind around the block.
    const iterator = (type, kind, tagText) => {
      java.forBlock[type] = (b, gen) => {
        const l = gen.loops_.findLast((o) => o.kind === kind);
        return l ? [tagText + l.name, ORDER]
          : [missing(b, gen, 'only inside a "for each" block'), ORDER];
      };
    };
    java.forBlock['math_number'] = (b) => [String(b.getFieldValue('NUM')), ORDER];
    java.forBlock['logic_boolean'] =
      (b) => [b.getFieldValue('BOOL') === 'TRUE' ? 'true' : 'false', ORDER];
    java.forBlock['text'] = (b) => [java.javaString(b.getFieldValue('TEXT')), ORDER];

    const cast = (raw, t) => {
      // Page mode wraps block text in marker characters; look past them.
      const v = raw.replace(/\u0001[^\u0002]*\u0002|\u0004[^\u0005]*\u0005|[\u0003\u0006]/g, '');
      if (!NUM.test(v)) return '(' + t + ') (' + raw + ')';
      return t === 'int' || t === 'long' ? String(Math.trunc(+v))
        : t === 'float' ? v + 'F' : v.includes('.') ? v : v + 'D';
    };

    const bare = (v) => v.replace(/\u0001[^\u0002]*\u0002|\u0004[^\u0005]*\u0005|[\u0003\u0006]/g, '').trim();
    // Drops one pair of parentheses around the whole text. Marker ids may
    // hold parentheses too, so those are stepped over.
    const unparen = (v) => {
      let depth = 0, open = -1, shut = -1;
      const re = /\u0001[^\u0002]*\u0002|\u0004[^\u0005]*\u0005|[\u0003\u0006]|"(?:[^"\\]|\\.)*"|[^]/g;
      for (let m; (m = re.exec(v));) {
        const c = m[0];
        if (/^[\u0001-\u0006\s]/.test(c)) continue;
        if (shut >= 0) return v; // more text after the closing one
        if (open < 0) {
          if (c !== '(') return v;
          open = m.index;
          depth = 1;
        } else if (c === '(') depth++;
        else if (c === ')' && --depth === 0) shut = m.index;
      }
      return shut < 0 ? v : v.slice(0, open) + v.slice(open + 1, shut) + v.slice(shut + 1);
    };
    const tag = (v, t) => bare(v).startsWith('/*@' + t + '*/');
    const untag = (v, t) => v.replace('/*@' + t + '*/', '');
    // Ports of the helper functions in the generator's mcelements.ftl and mcitems.ftl.
    const FN = {
      'opt.removeParentheses': unparen,
      toBlockPos: (x, y, z) => ([x, y, z].every((v) => tag(v, 'int'))
        ? 'new BlockPos(' : 'BlockPos.containing(') + [x, y, z].map(unparen).join(',') + ')',
      toResourceLocation: (s) => /^"[^+]*"$/.test(bare(s))
        ? 'ResourceLocation.tryParse(' + bare(s).toLowerCase() + ')'
        : 'ResourceLocation.tryParse((' + s + ').toLowerCase(java.util.Locale.ENGLISH))',
      toArmorSlot: (v) => ({ 0: 'FEET', 1: 'LEGS', 2: 'CHEST', 3: 'HEAD' })[bare(v).replace('/*@int*/', '')]
        ? 'EquipmentSlot.' + ({ 0: 'FEET', 1: 'LEGS', 2: 'CHEST', 3: 'HEAD' })[bare(v).replace('/*@int*/', '')]
        : 'EquipmentSlot.byTypeAndIndex(EquipmentSlot.Type.ARMOR, ' + cast(v, 'int') + ')',
      toAxis: (d) => ({ EAST: 'X', WEST: 'X', UP: 'Y', DOWN: 'Y', NORTH: 'Z', SOUTH: 'Z' })[bare(d).replace('Direction.', '')]
        ? 'Direction.Axis.' + ({ EAST: 'X', WEST: 'X', UP: 'Y', DOWN: 'Y', NORTH: 'Z', SOUTH: 'Z' })[bare(d).replace('Direction.', '')]
        : d + '.getAxis()',
      mappedBlockToBlock: (b) => tag(b, 'BlockState') ? untag(b, 'BlockState') + '.getBlock()' : b,
      mappedBlockToBlockStateCode: (b) => tag(b, 'BlockState') ? untag(b, 'BlockState')
        : b + '.defaultBlockState()',
      mappedMCItemToItem: (i) => tag(i, 'ItemStack') ? untag(i, 'ItemStack') + '.getItem()'
        : i + (i.includes('Blocks.') ? '.asItem()' : ''),
      mappedMCItemToItemStackCode: (i, n = '1') => tag(i, 'ItemStack') ? untag(i, 'ItemStack')
        : 'new ItemStack(' + i + (n === '1' ? ')' : ',' + (/^\d+$/.test(n) ? n : '(int)(' + n + ')') + ')'),
    };

    // ---- shared with core-blocks.js ----

    // What to write for an empty or impossible input, by Blockly check.
    const NOTHING = { Number: '0', Boolean: 'false', String: '""', MCItem: '/*@ItemStack*/ItemStack.EMPTY',
      MCItemBlock: 'Blocks.AIR', Direction: 'Direction.NORTH', Vector: 'Vec3.ZERO',
      Entity: '((Entity) null)', DamageSource: '((DamageSource) null)',
      ProjectileEntity: '((Projectile) null)', DimensionType: 'Level.OVERWORLD' };
    const checkOf = (b) => b?.outputConnection?.getCheck() || null;
    // The kinds the place around a value block accepts, or null for any.
    const wanted = (b) => {
      const to = b.outputConnection?.targetConnection;
      const p = to?.getSourceBlock();
      if (!p) return null;
      // What a function returns; the slot itself may not say so.
      if (p.type === 'forge_function' || p.type === 'forge_return') {
        return JAVA_KIND[java.ret_] ? [JAVA_KIND[java.ret_]] : null;
      }
      if (to.getCheck()) return to.getCheck();
      return p.type === 'logic_ternary_op' ? wanted(p) || leaf(p) : null;
    };
    // An "if ... then ... else" value is of the kind of its first typed side.
    const leaf = (b) => b?.type === 'logic_ternary_op'
      ? leaf(b.getInputTargetBlock('THEN')) || leaf(b.getInputTargetBlock('ELSE')) : checkOf(b);
    // An input that allows Null means: leave empty for none.
    const kindOf = (list) => (list || []).includes('Null') ? undefined : (list || []).find((k) => NOTHING[k]);
    const nothing = (gen, list) => {
      const code = NOTHING[kindOf(list)] || 'null';
      addImports(gen, code);
      return code;
    };
    const missing = (b, gen, note) => {
      const v = nothing(gen, checkOf(b) || wanted(b));
      const [, t, rest] = /^(\/\*@\w+\*\/)?(.*)$/.exec(v);
      return (t || '') + '/* ' + note + ' */ ' + rest;
    };
    const input = (b, gen, name) => gen.valueToCode(b, name, 99) ||
      nothing(gen, b.getInput(name)?.connection.getCheck());
    const TAGS = { MCItem: '/*@ItemStack*/', MCItemBlock: '/*@BlockState*/' };
    const tagFor = (list) => TAGS[kindOf(list)] || '';
    // Input code turned into the wanted kind: items as stacks, blocks as states.
    const fit = (b, gen, name, want) => {
      const kid = b.getInputTargetBlock(name);
      const has = checkOf(kid);
      const kind = kindOf(want);
      if (!kid) return nothing(gen, want).replace(/^\/\*@\w+\*\//, '').replace(/^Blocks\.AIR$/, 'Blocks.AIR.defaultBlockState()');
      if (has && want && !has.some((h) => want.includes(h))) {
        return '/* needs ' + want[0] + ', got ' + has[0] + ' */ ' + nothing(gen, want).replace(/^\/\*@\w+\*\//, '')
          .replace(/^Blocks\.AIR$/, 'Blocks.AIR.defaultBlockState()');
      }
      const v = gen.valueToCode(b, name, 99);
      const out = kind === 'MCItem' ? FN.mappedMCItemToItemStackCode(v)
        : kind === 'MCItemBlock' ? FN.mappedBlockToBlockStateCode(v) : v;
      addImports(gen, bare(out));
      return out;
    };
    const JAVA_KIND = { double: 'Number', boolean: 'Boolean', String: 'String', Entity: 'Entity', ItemStack: 'MCItem' };
    const typedInput = (b, gen, name, type) => fit(b, gen, name, [JAVA_KIND[type]]);

    // Java text without strings and comments, to look for names in.
    const names = (code) => bare(code).replace(/"(?:[^"\\]|\\.)*"/g, '""').replace(/\/\*.*?\*\//g, '');
    const addImports = (gen, text) => {
      for (const n of names(text).match(/(?<![\w.])[A-Z]\w+/g) || []) {
        if (IMPORTS[n]) gen.imports_.add(IMPORTS[n]);
      }
    };
    // Note the event values and imports some Java text needs; returns a
    // comment line instead when the event lacks one.
    const use = (gen, code) => {
      const plain = names(code);
      const used = DEPS.filter((d) => new RegExp('(?<!\\.)\\b' + d + '\\b').test(plain));
      const lack = used.filter((d) => !gen.depsAvail_.has(d));
      if (lack.length) return '// this event has no ' + lack.join(', ') + '\n';
      used.forEach((d) => gen.depsUsed_.add(d));
      addImports(gen, code);
      return '';
    };
    // Blocks that put what is inside them into a lambda or an inner class.
    const DELAYED = new Set(ROWS.filter((r) => /->|new Object\(|\(\)\s*\{/.test(r.code)).map((r) => r.type));
    java.mc_ = { bare, unparen, cast, input, typedInput, fit, checkOf, wanted, leaf, tagFor, missing, use,
      kindOf, JAVA_KIND, isDelayed: (t) => DELAYED.has(t) };

    const addRow = (r) => {
      // Inputs the template itself compares with null.
      r.nullable = [...r.code.matchAll(/input\$(\w+)\s*[!=]=\s*["']null["']/g)].map((m) => m[1]);
      try {
        r.render = compile(r.code);
      } catch (e) {
        r.render = () => { throw e; };
      }
      java.forBlock[r.type] = function (block, gen) {
        // A helper may pull in other helpers; each goes once into the class.
        const addHelper = (f) => {
          const h = ROWS.helpers[f];
          if (!h || !gen.helpers_ || gen.helpers_.has(f)) return;
          gen.helpers_.set(f, '');
          const text = h.replace(HELPER, (_, g) => (addHelper(g), ''))
            .replace(/new ResourceLocation\(/g, 'ResourceLocation.tryParse(').trim() + '\n';
          gen.helpers_.set(f, text);
          addImports(gen, text);
        };
        const depth = gen.loops_.length;
        const loop = /(entity|itemstack|direction)iterator/.exec(r.code);
        const kind = r.type === 'mc_wait' ? 'wait' : loop ? loop[1] : 'plain';
        const clash = loop && gen.loops_.some((l) => l.kind === kind);
        const iter = loop && loop[0] + (clash ? depth : '');
        const inputs = {};
        for (const [, n] of r.code.matchAll(/input\$(\w+)/g)) {
          inputs[n] ??= input(block, gen, n);
        }
        // Local names of this template get a number when an input already
        // uses them, and always when it wraps other blocks.
        const inner = bare(Object.values(inputs).join(' '));
        const nests = /statement\$/.test(r.code);
        let suffix = nests ? depth + 1 : '';
        const locals = new Set(r.code.match(/(?<![\w.$])_[A-Za-z]\w*/g));
        const taken = (s) => [...locals].some((n) => new RegExp('(?<!\\w)' + n + s + '(?![0-9])').test(inner));
        for (let i = +suffix || 1; locals.size && taken(suffix); i++) suffix = i + 1;
        const ctx = {
          // Templates compare inputs with "null"; hide the page's markers for that.
          I: (n) => { const v = inputs[n] ?? 'null';
            return /^(null|\(\(\w+\) null\))$/.test(bare(v)) ? (r.nullable.includes(n) ? 'null' : bare(v)) : v; },
          L: (s) => {
            s = s.replace(/(?<![\w.])_[A-Za-z]\w*/g, (n) => n + suffix);
            if (gen.ret_ && gen.ret_ !== 'void' && !gen.loops_.some((l) => l.kind === 'wait')) {
              s = s.replace(/\breturn;/g, gen.ret_ === 'int' ? 'return 0;' : 'return ' + NOTHING[JAVA_KIND[gen.ret_]].replace(/^\/.*\//, '') + ';');
            }
            return clash ? s.replace(/\w+iterator\b/g, (n) => n === loop[0] ? iter : n) : s;
          },
          F: (n) => block.getFieldValue(n) ?? undefined,
          FM: (n, t) => gen.field_(block, n, t),
          ST: (n, width) => {
            gen.loops_.push({ kind, name: iter });
            const body = gen.statementToCode(block, n);
            gen.loops_.pop();
            return body.replace(/^ {4}/gm, ' '.repeat(width));
          },
          helper: addHelper,
          cbi: block.id.replace(/\W/g, '').slice(0, 6),
          map: (k, list, idx) => {
            const v = ROWS.maps[list]?.[k];
            return v ? v[+(idx || 0)] ?? v[0] : k;
          },
          cast: (t, raw) => cast(raw, t), FN,
          // Stable UUID text from a name, like MCreator's workspace UUIDs.
          uuid: (name) => {
            let h = [0x811c9dc5, 0x01000193, 0x9e3779b9, 0x85ebca6b];
            for (const ch of String(name)) h = h.map((x, i) => Math.imul(x ^ ch.charCodeAt(0), 16777619 + i * 2));
            const x = h.map((v) => (v >>> 0).toString(16).padStart(8, '0')).join('');
            return x.slice(0, 8) + '-' + x.slice(8, 12) + '-4' + x.slice(13, 16) + '-8' + x.slice(17, 20) + '-' + x.slice(20, 32);
          },
        };
        let code = r.render(ctx).trim();
        if (!bare(code)) return '';
        const lack = use(gen, code);
        if (lack) {
          const note = r.type.slice(3) + ': ' + lack.slice(3, -1);
          return block.outputConnection ? [missing(block, gen, note), ORDER] : '// ' + note + '\n';
        }
        // Project rule: no deprecated ResourceLocation constructors.
        code = code.replace(/new ResourceLocation\(/g, 'ResourceLocation.tryParse(');
        if (block.outputConnection) {
          // Keep a leading type tag outside the parentheses: helpers look for it.
          const [, t, rest] = /^(\/\*@\w+\*\/)?([\s\S]*)$/.exec(code);
          // Some give a subclass, which javac then refuses to test for others.
          if (r.def.output === 'Entity') {
            gen.imports_.add(ENTITY);
            return ['((Entity) ' + (/^\(.*\)$|^[\w.]+$/s.test(bare(rest)) && !/\?|instanceof/.test(bare(rest)) ? rest : '(' + rest + ')') + ')', ORDER];
          }
          return [(t || '') + (/^[\w.]+$/.test(bare(rest)) ? rest : '(' + rest + ')'), ORDER];
        }
        return code.endsWith(';') || code.endsWith('}') ? code + '\n' : code + ';\n';
      };
    };
    ROWS.forEach(addRow);
    // Blocks of the project itself, see own-blocks.js.
    api.add = (r) => {
      Blockly.common.defineBlocksWithJsonArray([r.def]);
      if (/->|new Object\(|\(\)\s*\{/.test(r.code)) DELAYED.add(r.type);
      addRow(r);
    };
    iterator('entity_iterator', 'entity', '');
    iterator('mc_itemstack_iterator', 'itemstack', '/*@ItemStack*/');
    iterator('mc_direction_iterator', 'direction', '');
  }

  // Toolbox ids of MCreator -> this page's categories.
  function toolboxBlocks(id) {
    return ROWS.filter((r) => r.toolbox === id && r.status === 'ok').map((r) =>
      ({ kind: 'block', blockxml: '<block type="' + r.type + '">' + r.init + '</block>' }));
  }

  const api = { ROWS, IMPORTS, install, toolboxBlocks, DEPS };
  if (node) module.exports = api;
  else root.McBlocks = api;
})(this);

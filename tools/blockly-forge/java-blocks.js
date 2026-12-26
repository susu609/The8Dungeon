/*
 * Blocks that show existing Java (see java-parse.js for the template they
 * carry) and print it back. Untouched blocks print their original text;
 * blocks from the toolbox can be added between them.
 */
(function (root) {
  const node = typeof module !== 'undefined';
  const Parse = node ? require('./java-parse.js') : root.JavaParse;
  const Blocks = node ? require('./blocks.js') : root.ForgeBlocks;

  const COLOURS = {
    class: 30, event: 230, function: 290, field: 150, values: 150, comment: '#5b6a5b',
    if: 210, loop: 120, switch: 210, case: 200, try: 20, block: 120,
    var: 150, exit: 0, own: 290, call: 175, code: 250,
  };
  const TIPS = {
    event: 'Forge calls this method when the event in its parameter happens.',
    own: 'Calls a method of this class. Right-click: Go to definition.',
    function: 'A method of this class.',
    comment: 'A comment. It does nothing when the mod runs.',
  };
  const MARKS = '(?:\\u0001[^\\u0002]*\\u0002|\\u0004[^\\u0005]*\\u0005|[\\u0003\\u0006])*';
  const LINE = new RegExp('^(?=' + MARKS + '[^\\n\\u0001-\\u0006])', 'gm');
  // n < 0: \v marks one column to the left, taken off at the end.
  const indent = (code, n) => (n ? code.replace(LINE, (n > 0 ? ' ' : '\v').repeat(Math.abs(n))) : code);
  // The same for code that starts on a line already begun.
  const hang = (code, n) => (n ? indent(code, n).slice(Math.abs(n)) : code);
  const LEFT = new RegExp('^( *)(' + MARKS + ')(\\v+)', 'gm');
  const settle = (code) => code.replace(LEFT, (_, s, m, v) => s.slice(v.length) + m);
  const plain = (code) => code.replace(new RegExp(MARKS, 'g'), '');

  // Types a parameter may have to stand for the tools' entity and world.
  const ENTITY = /^(final )?(Server|Local|Abstract)?(Player|Entity)$|^(final )?(LivingEntity|Mob|PathfinderMob|Monster)$/;
  const WORLD = /^(final )?((Server|Client)?Level|(Server)?LevelAccessor)$/;

  function installBlocks(Blockly) {
    const shape = {
      // Shown when the block is folded.
      toString(max) {
        const { k, t } = this.src_;
        const get = (n) => this.getFieldValue(n) || '';
        if (get('NAME')) return k + ' ' + get('NAME') + ' (' + get('PARAMS') + ')';
        const text = k + ' ' + t.filter((x) => x.f && !x.c).map((x) => get(x.f)).join(' ');
        return max && text.length > max ? text.slice(0, max) + '…' : text;
      },
      saveExtraState() { return this.src_; },
      loadExtraState(state) { this.src_ = state; this.build_(); },
      build_() {
        const { k, t } = this.src_;
        this.setColour(COLOURS[k] ?? 250);
        this.setTooltip(() => {
          const full = t.filter((x) => x.f && x.r).map((x) => x.r).join('\n');
          return (TIPS[k] ? TIPS[k] + '\n' : '') + full.slice(0, 900);
        });
        let row = null;
        for (const item of t) {
          if (item.f) {
            row = row || this.appendDummyInput();
            if (item.l) row.appendField(item.l);
            const field = new Blockly.FieldTextInput('');
            field.maxDisplayLength = item.f === 'IMPORTS' ? 24 : 72;
            field.setSpellcheck(false);
            row.appendField(field, item.f);
            if (item.e) row.appendField(item.e);
            if (item.n) row = null;
          } else if (item.d) {
            const input = this.appendStatementInput(item.d)
              .setCheck(item.m ? 'member' : null);
            if (item.l) input.appendField(item.l);
            row = null;
          }
        }
        const links = this.customContextMenu;
        this.customContextMenu = function (options) {
          links?.call(this, options);
          for (const [text, callback] of api.links(this)) options.push({ text, enabled: true, callback });
        };
        if (!this.inputList.length) this.appendDummyInput().appendField(';');
      },
    };
    const define = (type, init, more) => {
      Blockly.Blocks[type] = { src_: { k: 'code', t: [] }, init, ...shape, ...more };
    };
    define('java_class', function () { this.setColour(COLOURS.class); });
    define('java_member', function () {
      this.setPreviousStatement(true, 'member');
      this.setNextStatement(true, 'member');
    });
    define('java_stmt', function () {
      this.setPreviousStatement(true);
      this.setNextStatement(true);
    }, {
      customContextMenu(options) {
        const { k, t } = this.src_;
        if (k !== 'if' || t.some((x) => x.l === 'else')) return;
        options.push({ text: 'Add else', enabled: true, callback: () => addElse(Blockly, this) });
      },
    });
  }

  function addElse(Blockly, block) {
    const t = structuredClone(block.src_.t);
    const last = t.findLast((x) => x.d);
    const d = 'D' + t.length;
    if (last.nb) { // no braces: give the branch some
      delete last.nb;
      const at = t.indexOf(last);
      t[at - 1] = t[at - 1].trimEnd() + ' {\n';
      last.s = 'b';
      last.i = 4;
      t.splice(at + 1, 0, '\n}');
    }
    t.push(' else {', { d, l: 'else', s: 'e' }, '}');
    const before = JSON.stringify(block.src_);
    block.src_ = { ...block.src_, t };
    block.appendStatementInput(d).appendField('else');
    Blockly.Events.fire(new (Blockly.Events.get(Blockly.Events.BLOCK_CHANGE))(
      block, 'mutation', null, before, JSON.stringify(block.src_)));
  }

  function installGenerator(java) {
    const kids = (block, d) => {
      const out = [];
      for (let b = block.getInputTargetBlock(d); b; b = b.getNextBlock()) out.push(b);
      return out;
    };
    const text = (b, name) => b.getFieldValue(name) || '';
    const itemsOf = (b) => (b.src_ ? b.src_.t : []);

    // The code inside a body, without the newline at its end.
    function join(gen, list, sameLine) {
      let out = '';
      let tool = false; // the member above came from the toolbox
      for (const b of list) {
        let g = b.src_?.g || 0;
        if (g < 0 && !sameLine && !out) g = 0;
        let code = gen.blockToCode(b, true).replace(new RegExp('\\n(' + MARKS + ')$'), '$1');
        if (!plain(code)) continue;
        const isTool = /^forge_(event_handler|function)$/.test(b.type);
        // These come with the indent of a class body, and a line between.
        if (isTool) code = code.replace(new RegExp('^(' + MARKS + ') {4}', 'gm'), '$1');
        if (out && (tool || isTool)) g = Math.max(g, 1);
        tool = isTool;
        if (out) out += g < 0 && !/\/\/[^\n]*$/.test(plain(out)) ? ' ' : '\n';
        out += '\n'.repeat(Math.max(0, g)) + (g < 0 ? hang(code, b.src_?.x) : indent(code, b.src_?.x));
        if (gen.ended_.has(b.id) && b.getNextBlock()) {
          out += '\n// the blocks below never run'; // javac refuses them
          break;
        }
      }
      return out;
    }

    // Prints item (a body) after the text so far; returns the new text.
    function body(out, item, block, gen, pre, elseNext) {
      const list = kids(block, item.d);
      const inLoop = block.src_.k === 'loop' || block.src_.k === 'switch';
      const loop = inLoop ? { kind: 'plain' } : item.lam ? { kind: 'wait' } : null;
      if (loop) gen.loops_.push(loop);
      let code = join(gen, list, item.s === 'i');
      if (loop) gen.loops_.pop();
      if (pre) code = pre + (code ? '\n' + code : '');
      const by = item.i ?? 4;
      const one = list.length === 1 && !(elseNext && /^if\b/.test(plain(code)) && !/\belse\b/.test(plain(code)));
      if (!code) {
        if (item.s === 'e') return out + (item.w || '');
        if (item.nb) return out + '{\n}';
        return item.many ? out.trimEnd() : out.replace(/\n$/, '');
      }
      if (item.s === 'e') return out + '\n' + indent(code, by) + '\n';
      if (item.nb && !one) {
        return out.trimEnd() + ' {\n' + indent(code, 4) + '\n}';
      }
      if (item.s === 'b') return out + indent(code, by);
      const asBefore = list.every((b, i) => !i || b.src_?.g < 0) && !pre;
      if (asBefore) return out + hang(code, item.x);
      return out.trimEnd() + '\n' + indent(code, by) + (item.many ? '' : '\n');
    }

    function print(block, gen, pre) {
      const t = itemsOf(block);
      let out = '';
      t.forEach((item, i) => {
        if (typeof item === 'string') {
          // An else on the line under a body that just got braces.
          out += item;
        } else if (item.imp) out += '\u0007';
        else if (item.f) {
          const now = text(block, item.f);
          const code = item.r !== undefined && Parse.show(item) === now ? item.r : now;
          out += code ? gen.field_(block, item.f, code) : '';
        } else {
          const after = t[i + 1];
          out = body(out, item, block, gen, pre, typeof after === 'string' && /^\s*else/.test(after));
          pre = '';
        }
      });
      return out;
    }

    // What the tools' blocks may use inside an existing method: entity,
    // world, x, y, z come from its parameters.
    function method(block, gen) {
      const keep = {};
      const names = ['hasPlayer_', 'event_', 'depsAvail_', 'depsUsed_', 'ret_', 'loops_', 'vars_', 'inJava_'];
      for (const n of names) keep[n] = gen[n];
      const mods = text(block, 'MODS').split(' ').pop();
      gen.hasPlayer_ = false;
      gen.event_ = null;
      gen.loops_ = [];
      gen.inJava_ = true;
      gen.ret_ = { boolean: 'boolean', double: 'double', String: 'String', Entity: 'Entity',
        ItemStack: 'ItemStack' }[mods] || 'void';
      const params = text(block, 'PARAMS').replace(/@\w+\s*/g, '').split(/,(?![^<]*>)/)
        .map((s) => /^(.*)\s([\w$]+)$/.exec(s.trim())).filter(Boolean)
        .map((m) => ({ type: m[1], name: m[2] }));
      let deps = {};
      const event = params.find((p) => p.name === 'event');
      const known = event && Object.values(Blocks.EVENTS).find((e) => e.type === event.type);
      if (known) {
        gen.event_ = known;
        deps = gen.eventDeps_(known, (n, s) => s);
      } else {
        const who = params.find((p) => ENTITY.test(p.type));
        const level = params.find((p) => WORLD.test(p.type));
        const pos = params.find((p) => /^(final )?BlockPos$/.test(p.type));
        const at = pos || who;
        deps = {
          entity: who && 'Entity entity = ' + who.name + ';',
          world: level ? 'LevelAccessor world = ' + level.name + ';'
            : who && 'LevelAccessor world = ' + who.name + '.level();',
        };
        for (const c of ['x', 'y', 'z']) {
          deps[c] = at && 'double ' + c + ' = ' + at.name + '.get' + c.toUpperCase() + '();';
        }
      }
      // Names the method already uses for something of its own.
      const own = [block, ...gen.inside_(block)].filter((b) => b.src_)
        .flatMap((b) => itemsOf(b).filter((x) => x.f && x.f !== 'DOC').map((x) => text(b, x.f)));
      for (const d of Object.keys(deps)) {
        const taken = own.some((s) => new RegExp('[\\w>\\]]\\s+' + d + '\\s*([,;:=)]|$)').test(s) ||
          new RegExp('^' + d + '$').test(s));
        const same = params.find((p) => p.name === d);
        if (same && ((d === 'entity' && ENTITY.test(same.type)) || (d === 'world' && WORLD.test(same.type)))) {
          deps[d] = '';
        } else if (taken) delete deps[d];
      }
      const ctor = !/\w/.test(text(block, 'MODS').replace(/\b(public|protected|private)\b/g, ''));
      if (ctor) deps = {};
      gen.depsAvail_ = new Set(Object.keys(deps).filter((d) => deps[d] || deps[d] === ''));
      gen.depsUsed_ = new Set();
      gen.collectVars_(block);
      let out = print(block, gen);
      const lines = [];
      for (const d of ['entity', 'world', 'x', 'y', 'z']) {
        if (!gen.depsUsed_.has(d) || !deps[d]) continue;
        lines.push(deps[d]);
        if (d === 'entity') gen.imports_.add('net.minecraft.world.entity.Entity');
        if (d === 'world') gen.imports_.add('net.minecraft.world.level.LevelAccessor');
      }
      const vars = gen.varLines_();
      const pre = lines.join('\n') + (vars && lines.length ? '\n' : '') + vars.trimEnd();
      if (pre) {
        gen.ended_ = new Set();
        out = print(block, gen, pre);
      }
      for (const n of names) gen[n] = keep[n];
      return out;
    }

    java.forBlock['java_stmt'] = (block, gen) => print(block, gen) + '\n';
    java.forBlock['java_member'] = (block, gen) => (
      /^(event|function)$/.test(block.src_.k) ? method(block, gen) : print(block, gen)) + '\n';
    java.forBlock['java_class'] = (block, gen) => {
      const all = kids(block, itemsOf(block).findLast((x) => x.d)?.d);
      const mine = all.filter((b) => b.type === 'java_member').map((b) => text(b, 'NAME'));
      gen.members_(all, mine);
      gen.events_ = [];
      let out = settle(print(block, gen));
      const helpers = [...gen.helpers_.values()];
      if (helpers.length) {
        const end = out.lastIndexOf('}');
        out = out.slice(0, end) + helpers.map((h) => '\n' + gen.prefixLines(h, gen.INDENT)).join('') +
          out.slice(end);
      }
      if (gen.events_.length && !text(block, 'ANN').includes('EventBusSubscriber')) {
        gen.imports_.add('net.minecraftforge.fml.common.Mod');
        gen.imports_.add('net.susu609.the8dungeon.Susu609Mod');
        const mod = gen.events_.some((e) => e.modBus) ? ', bus = Mod.EventBusSubscriber.Bus.MOD' : '';
        const head = gen.field_(block, 'HEAD', '@');
        const at = out.indexOf(head.slice(0, head.indexOf('@')));
        const line = '@Mod.EventBusSubscriber(modid = Susu609Mod.MODID' + mod + ')\n';
        if (at >= 0 && gen.mark_) out = out.slice(0, at) + line + out.slice(at);
        else out = out.replace(text(block, 'HEAD'), () => line + text(block, 'HEAD'));
      }
      const has = itemsOf(block).find((x) => x.f === 'IMPORTS');
      const imports = has ? text(block, 'IMPORTS') : '';
      const pkg = text(block, 'PACKAGE');
      const names = [...imports.matchAll(/import ([\w.]+);/g)].map((m) => m[1]);
      const add = [...gen.imports_].sort().filter((i) => {
        const from = i.slice(0, i.lastIndexOf('.'));
        return !names.includes(i) && !imports.includes('import ' + from + '.*;') && from !== pkg;
      }).map((i) => {
        const clash = names.find((n) => n.split('.').pop() === i.split('.').pop());
        return clash ? '// not imported, ' + clash + ' has the same name: ' + i : 'import ' + i + ';';
      });
      return out.replace('\u0007', () => (add.length ? (has ? '\n' : '\n\n') + add.join('\n') : ''));
    };
  }

  function install(Blockly, java) {
    installBlocks(Blockly);
    installGenerator(java);
  }

  // Name and path of a java_class block, live or saved.
  const nameIn = (head) => (/\b(?:class|interface|enum|record)\s+([\w$]+)/.exec(head || '') || [])[1] || 'Untitled';

  const TOOLBOX = [
    ['member', 'private static void doSomething(Player player) {\n}'],
    ['member', 'private static final int LIMIT = 10;'],
    ['stmt', 'int count = 0;'],
    ['stmt', 'count = 1;'],
    ['stmt', 'doSomething(player);'],
    ['stmt', 'if (player.isAlive()) {\n}'],
    ['stmt', 'if (player.isAlive()) {\n} else {\n}'],
    ['stmt', 'for (Player other : level.players()) {\n}'],
    ['stmt', 'while (count > 0) {\n}'],
    ['stmt', 'try {\n} catch (RuntimeException e) {\n}'],
    ['stmt', 'return;'],
    ['stmt', 'return count;'],
    ['stmt', '// Why this is here'],
  ].map(([kind, src]) => ({ kind: 'block', ...Parse.snippet(src, kind) }));

  // links(block) -> [[label, run]]: menu entries, filled in by the page.
  const api = { install, nameIn, TOOLBOX, plain, links: () => [] };
  if (node) module.exports = api;
  else root.JavaBlocks = api;
})(this);

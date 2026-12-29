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
    ann: '#8a8420', expr: '#5d6468',
  };
  const TIPS = {
    event: 'Forge calls this method when the event in its parameter happens.',
    own: 'Calls a method of this class. Right-click: Go to definition.',
    function: 'A method of this class.',
    comment: 'A comment. It does nothing when the mod runs.',
    expr: 'Custom code: any Java value. A block of the toolbox can take its place.',
    ann: 'An annotation. Drop it above a function or field, or into the empty slot above a class name.',
  };
  // Imports the annotations of the toolbox need.
  const ANN_IMPORTS = {
    SubscribeEvent: ['net.minecraftforge.eventbus.api.SubscribeEvent'],
    Mod: ['net.minecraftforge.fml.common.Mod'],
    OnlyIn: ['net.minecraftforge.api.distmarker.OnlyIn', 'net.minecraftforge.api.distmarker.Dist'],
    NotNull: ['org.jetbrains.annotations.NotNull'],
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
    // Annotations and comments leave alone; Ctrl takes what is below too.
    const Base = Blockly.dragging?.BlockDragStrategy;
    const Strategy = Base && class extends Base {
      shouldHealStack(e) { return !(e && (e.ctrlKey || e.metaKey)); }
    };
    const shape = {
      // Shown when the block is folded.
      toString(max) {
        const { k, t } = this.src_;
        const get = (n) => this.getFieldValue(n) || '';
        if (get('NAME')) return k + ' ' + get('NAME') + ' (' + get('PARAMS') + ')';
        if (k === 'expr') return get('CODE');
        const text = k + ' ' + t.filter((x) => (x.f || x.v) && !x.c)
          .map((x) => (x.f ? get(x.f) : this.getInputTargetBlock(x.v)?.toString() || '')).join(' ');
        return max && text.length > max ? text.slice(0, max) + '…' : text;
      },
      saveExtraState() { return this.src_; },
      // Also runs on a block in use (undo, a new slot): keeps what it holds.
      loadExtraState(state) {
        this.src_ = state;
        if (!this.inputList.length) return this.build_();
        const values = {};
        const held = {};
        for (const input of this.inputList) {
          for (const f of input.fieldRow) if (f.name) values[f.name] = f.getValue();
          const kid = input.connection?.targetBlock();
          if (kid) held[input.name] = kid;
        }
        Blockly.Events.disable();
        try {
          for (const kid of Object.values(held)) kid.unplug(false);
          for (const input of [...this.inputList]) this.removeInput(input.name || '', true);
          while (this.inputList.length) this.inputList.pop().dispose();
          this.build_();
          for (const [f, value] of Object.entries(values)) if (this.getField(f)) this.setFieldValue(value, f);
          for (const [d, kid] of Object.entries(held)) {
            this.getInput(d)?.connection.connect(kid.previousConnection || kid.outputConnection);
          }
        } finally { Blockly.Events.enable(); }
      },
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
            if (k === 'ann') field.setValidator((v) => v.replace(/^[\s@]+/, ''));
            row.appendField(field, item.f);
            if (item.e) row.appendField(item.e);
            if (item.n) row = null;
          } else if (item.v) {
            // On the line of the fields before it.
            this.setInputsInline(true);
            this.appendValueInput(item.v).setCheck(/^(if|else if|while)$/.test(item.l) ? 'Boolean' : null)
              .appendField(item.l);
            row = null;
          } else if (item.d) {
            const input = this.appendStatementInput(item.d)
              .setCheck(item.ann ? 'annotation' : item.m ? 'member' : null);
            if (item.l) input.appendField(item.l);
            row = null;
          }
        }
        if (Strategy && (k === 'ann' || k === 'comment')) this.setDragStrategy?.(new Strategy(this));
        if (k === 'comment' && this.type === 'java_member') { // also fits in a slot
          this.previousConnection.setCheck(['annotation', 'member']);
          this.nextConnection.setCheck(['annotation', 'member']);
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
    define('java_expr', function () { this.setOutput(true); });
    define('java_ann', function () {
      // 'member': can be dropped between members, see watch().
      this.setPreviousStatement(true, ['annotation', 'member']);
      this.setNextStatement(true, ['annotation', 'member']);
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

  // ---- annotations ----

  const slotOf = (block) => block.getInput('ANN')?.connection;
  function* chain(block) { for (; block; block = block.getNextBlock()) yield block; }
  const inSlot = (block) => {
    const holder = block.getSurroundParent();
    return !!holder && [...chain(slotOf(holder)?.targetBlock())].includes(block);
  };

  const isNote = (b) => b.type === 'java_ann' || (b.type === 'java_member' && b.src_.k === 'comment');

  // Only annotations and comments may be dropped into a slot.
  function checker(Blockly) {
    return class extends Blockly.ConnectionChecker {
      doDragChecks(a, b, distance) {
        const [x, y] = [a.getSourceBlock(), b.getSourceBlock()];
        // Parts of a command and ordinary blocks do not mix.
        const [p, q] = [a, b].map((c) => !!c.getCheck()?.includes('cmd'));
        if (p !== q) return false;
        if ((!isNote(y) && isNote(x) && inSlot(x)) || (!isNote(x) && isNote(y) && inSlot(y))) return false;
        return super.doDragChecks(a, b, distance);
      }
    };
  }

  function reshape(Blockly, block, state) {
    const before = JSON.stringify(block.src_);
    block.loadExtraState(state);
    Blockly.Events.fire(new (Blockly.Events.get(Blockly.Events.BLOCK_CHANGE))(
      block, 'mutation', null, before, JSON.stringify(state)));
  }

  // An annotation dropped above a member moves into it, so both travel
  // together. A function with @SubscribeEvent is an event, and back.
  function watch(Blockly, ws) {
    const settleIn = (top) => {
      const list = [...chain(top)];
      const at = list.findIndex((b) => b.type !== 'java_ann');
      const below = list[at]; // a comment may stand between
      const member = list.find((b) => !isNote(b));
      if (member?.type !== 'java_member' || /^(values|code)$/.test(member.src_.k)) return;
      if (!slotOf(member)) {
        const state = structuredClone(member.src_);
        state.t.unshift({ d: 'ANN', ann: 1 });
        reshape(Blockly, member, state);
      }
      const above = top.previousConnection.targetConnection;
      below.previousConnection.disconnect();
      if (above) {
        top.previousConnection.disconnect();
        above.connect(below.previousConnection);
      }
      const old = slotOf(member).targetBlock();
      if (old) old.previousConnection.disconnect();
      slotOf(member).connect(top.previousConnection);
      if (old) list[at - 1].nextConnection.connect(old.previousConnection);
    };
    // The blank lines above a member stay in place when a comment above it
    // comes or goes.
    const setGap = (b, g) => {
      if ((b.src_.g || 0) === (g || 0)) return;
      const state = structuredClone(b.src_);
      if (g) state.g = g; else delete state.g;
      reshape(Blockly, b, state);
    };
    const moves = []; // seen while a drag was going on
    const keepGaps = (e) => {
      const b = ws.getBlockById(e.blockId);
      if (b?.type !== 'java_member') return;
      const isComment = (x) => x?.type === 'java_member' && x.src_.k === 'comment';
      const from = e.oldParentId && ws.getBlockById(e.oldParentId);
      if (isComment(from) && !isComment(b.getPreviousBlock()) && !b.src_.g) setGap(b, from.src_.g);
      if (!isComment(b) || e.oldParentId === e.newParentId) return;
      const below = b.getNextBlock();
      if (inSlot(b) || !b.getPreviousBlock() || below?.type !== 'java_member') return;
      setGap(b, below.src_.g || b.src_.g);
      setGap(below, 0);
    };
    ws.addChangeListener((e) => {
      // Undo and loading replay what was settled before.
      if (e.isUiEvent || !e.recordUndo) return;
      if (e.type === Blockly.Events.BLOCK_MOVE) moves.push(e);
      if (ws.isDragging()) return;
      const group = Blockly.Events.getGroup();
      Blockly.Events.setGroup(e.group);
      try {
        moves.splice(0).forEach(keepGaps);
        for (const b of ws.getBlocksByType('java_ann')) {
          if (b.getPreviousBlock()?.type !== 'java_ann' && !inSlot(b)) settleIn(b);
        }
        for (const b of ws.getBlocksByType('java_member')) {
          if (!slotOf(b) || !/^(event|function)$/.test(b.src_.k)) continue;
          const mods = b.src_.t.find((x) => x.f === 'MODS');
          if (!mods || mods.l === 'constructor') continue;
          const k = [...chain(slotOf(b).targetBlock())]
            .some((x) => /^SubscribeEvent\b/.test(x.getFieldValue('ANN'))) ? 'event' : 'function';
          if (k === b.src_.k) continue;
          const state = structuredClone(b.src_);
          state.k = state.t.find((x) => x.f === 'MODS').l = k;
          reshape(Blockly, b, state);
        }
      } finally { Blockly.Events.setGroup(group); }
    });
  }

  // An expression that was a field of its statement: into a block.
  function plugIn(b, t) {
    t.forEach((x, i) => {
      if (!x.f || x.f === 'LEFT' || x.c || !(b.fields?.[x.f]) ||
        !/^(if|else if|while|switch|synchronized|return|throw|yield|->|[-+*/%&|^]?=)$/.test(x.l || '')) return;
      const after = t.slice(i + 1).find((y) => typeof y !== 'string');
      if (after && (after.lam || (after.l === '' && b.extraState.k !== 'switch'))) return; // split by a body
      const { f, l, r } = x;
      const code = { f: 'CODE', l: 'code', ...(r !== undefined ? { r } : {}) };
      b.inputs = { ...b.inputs, [f]: { block: { type: 'java_expr',
        extraState: { k: 'expr', t: [code] }, fields: { CODE: b.fields[f] } } } };
      t[i] = { v: f, l };
      const { [f]: gone, ...fields } = b.fields;
      b.fields = fields;
    });
  }

  // Saves from when annotations and comments were text fields of the block.
  function migrate(state) {
    const walk = (b) => {
      const t = b.extraState?.t || [];
      if (/^java_(stmt|member)$/.test(b.type)) plugIn(b, t);
      const at = b.type === 'java_ann' ? -1 : t.findIndex((x) => x.f === 'ANN');
      if (at >= 0) {
        const { ANN: now, ...fields } = b.fields;
        const code = t[at].r !== undefined && Parse.show(t[at]) === now ? t[at].r : now;
        try {
          const glue = typeof t[at + 1] === 'string' ? t[at + 1] : '';
          const kids = code.trim() ? Parse.annotations(code + glue) : [];
          t.splice(at, glue ? 2 : 1, { d: 'ANN', ann: 1 });
          b.fields = fields;
          const first = kids.reduceRight((below, kid) => (
            below ? { ...kid, next: { block: below } } : kid), null);
          if (first) b.inputs = { ...b.inputs, ANN: { block: first } };
        } catch (e) {} // broken text stays a field
      }
      const doc = b.extraState?.k === 'comment' ? -1 : t.findIndex((x) => x.f === 'DOC');
      let last = b;
      if (doc > 0) {
        const { DOC, ...fields } = b.fields;
        const [open, field, close] = t.splice(doc - 1, 3);
        delete field.n;
        const w = /\s*$/.exec(close)[0];
        const end = close.slice(0, close.length - w.length);
        const note = { type: 'java_member', fields: { DOC },
          extraState: { k: 'comment', t: [open, field, ...(end ? [end] : [])] } };
        b.fields = fields;
        if (b.type === 'java_class') {
          note.extraState.w = w;
          if (!t.some((x) => x.ann)) t.splice(doc - 1, 0, { d: 'ANN', ann: 1 });
          const first = b.inputs?.ANN?.block;
          if (first) note.next = { block: first };
          b.inputs = { ...b.inputs, ANN: { block: note } };
        } else { // the comment takes this place, the member goes below it
          const { x, y, next, ...rest } = b;
          const { g, x: by } = rest.extraState;
          if (g) note.extraState.g = g;
          if (by) note.extraState.x = by;
          delete rest.extraState.g;
          last = next ? { ...rest, next } : rest;
          for (const k of Object.keys(b)) if (k !== 'x' && k !== 'y') delete b[k];
          Object.assign(b, note, { next: { block: last } });
        }
      }
      for (const i of Object.values(last.inputs || {})) if (i.block) walk(i.block);
      if (last.next?.block) walk(last.next.block);
    };
    for (const b of state?.blocks?.blocks || []) walk(b);
    return state;
  }

  const ownImports = (block) => {
    try { return JSON.parse(block.data || '{}').imports || []; } catch (e) { return []; }
  };
  const addImport = (block, name) => {
    block.data = JSON.stringify({ imports: [...new Set([...ownImports(block), name])] });
  };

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
    reshape(Blockly, block, { ...block.src_, t });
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
      let noted = false; // the block above, an annotation or comment
      for (const b of list) {
        let g = b.src_?.g || 0;
        if (g < 0 && !sameLine && !out) g = 0;
        let code = gen.blockToCode(b, true).replace(new RegExp('\\n(' + MARKS + ')$'), '$1');
        if (!plain(code)) continue;
        const isTool = /^forge_(event_handler|function|command)$/.test(b.type);
        // These come with the indent of a class body, and a line between.
        if (isTool) code = code.replace(new RegExp('^(' + MARKS + ') {4}', 'gm'), '$1');
        if (out && (tool || isTool)) g = Math.max(g, 1);
        if (noted && (isTool || noted.type === 'java_ann')) g = 0;
        noted = isNote(b) && b;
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

    // What is plugged in, without the brackets a tool block has around it.
    function value(block, item, gen) {
      const code = gen.valueToCode(block, item.v, 99);
      if (code && block.getInputTargetBlock(item.v).src_) return code;
      if (code) {
        const inner = gen.mc_.unparen(code.replace(/\/\*@\w+\*\//g, ''));
        return gen.mc_.unparen(inner);
      }
      return /^(if|else if|while)$/.test(item.l) ? 'false' : /^(return|throw|yield)$/.test(item.l) ? '' : 'null';
    }

    // Imports of the classes chosen from the suggestions, kept in block.data
    // and used while the block still names them.
    java.ownImports_ = function (block) {
      const all = ownImports(block);
      if (!all.length) return;
      const now = [...block.getFields()].map((f) => f.getValue()).join(' ');
      for (const i of all) {
        if (new RegExp('(?<![\\w.$])' + i.split('.').pop() + '(?![\\w$])').test(now)) this.imports_.add(i);
      }
    };
    function print(block, gen, pre) {
      gen.ownImports_(block);
      const t = itemsOf(block);
      let out = '';
      t.forEach((item, i) => {
        if (typeof item === 'string') {
          // An else on the line under a body that just got braces.
          out += item;
        } else if (item.v) out += value(block, item, gen);
        else if (item.imp) out += '\u0007';
        else if (item.ann) for (const b of kids(block, item.d)) out += gen.blockToCode(b, true);
        else if (item.f) {
          const now = text(block, item.f);
          const code = item.r !== undefined && Parse.show(item) === now ? item.r
            : item.f === 'IMPORTS' ? now.replace(/;\s+(?=import\b)/g, ';\n') : now;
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
      const lost = {}; // taken names -> the line that would declare them
      for (const d of Object.keys(deps)) {
        const taken = own.some((s) => new RegExp('[\\w>\\]]\\s+' + d + '\\s*([,;:=)]|$)').test(s) ||
          new RegExp('^' + d + '$').test(s));
        const same = params.find((p) => p.name === d);
        if (same && ((d === 'entity' && ENTITY.test(same.type)) || (d === 'world' && WORLD.test(same.type)))) {
          deps[d] = '';
        } else if (taken) {
          lost[d] = deps[d];
          delete deps[d];
        }
      }
      const ctor = !/\w/.test(text(block, 'MODS').replace(/\b(public|protected|private)\b/g, ''));
      if (ctor) deps = {};
      gen.depsAvail_ = new Set(Object.keys(deps).filter((d) => deps[d] || deps[d] === ''));
      gen.depsUsed_ = new Set();
      gen.collectVars_(block);
      let out = print(block, gen);
      // The method has that very line, written by an earlier block: use it.
      const there = Object.keys(lost).filter((d) => !ctor && lost[d] && plain(out).includes(lost[d]));
      if (there.length) {
        there.forEach((d) => gen.depsAvail_.add(d));
        gen.ended_ = new Set();
        out = print(block, gen);
      }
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

    java.forBlock['java_ann'] = (block, gen) => {
      const now = text(block, 'ANN');
      if (!now.trim()) return '';
      if (!inSlot(block) && ![...chain(block)].some((b) => b.type !== 'java_ann')) {
        return '// @' + now + ' has nothing below it\n';
      }
      const name = /^\w+/.exec(now)?.[0];
      for (const i of ANN_IMPORTS[name] || []) gen.imports_.add(i);
      if (/\bSusu609Mod\./.test(now)) gen.imports_.add('net.susu609.the8dungeon.Susu609Mod');
      return print(block, gen) + (block.src_.w ?? '\n');
    };
    java.forBlock['java_expr'] = (block, gen) => {
      const code = print(block, gen);
      if (!plain(code).trim()) return ['', 0];
      // Inside the tools' blocks more code may stand around it.
      const own = block.getParent()?.src_ || /^[\w$.]+(\([^()]*\))?$|^"(?:\\.|[^"\\])*"$/.test(plain(code));
      return [own ? code : '(' + code + ')', 0];
    };
    java.forBlock['java_stmt'] = (block, gen) => print(block, gen) + '\n';
    java.forBlock['java_member'] = (block, gen) => (
      /^(event|function)$/.test(block.src_.k) ? method(block, gen) : print(block, gen)) +
      ((inSlot(block) && block.src_.w) || '\n');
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
      if (gen.events_.length && !kids(block, 'ANN').some((b) => text(b, 'ANN').includes('EventBusSubscriber'))) {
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
    ['member', '// What comes next'],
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
    ['stmt', 'throw new IllegalStateException("Why");'],
    ['stmt', 'break;'],
    ['stmt', 'continue;'],
    ['stmt', '// Why this is here'],
  ].map(([kind, src]) => ({ kind: 'block', ...Parse.snippet(src, kind) }));
  TOOLBOX.push({ kind: 'block', type: 'java_expr', fields: { CODE: 'player.getHealth()' },
    extraState: { k: 'expr', t: [{ f: 'CODE', l: 'code' }] } });
  const ANNOTATIONS = ['SubscribeEvent', 'Override', 'OnlyIn(Dist.CLIENT)',
    'Mod.EventBusSubscriber(modid = Susu609Mod.MODID)', 'Deprecated',
  ].map((text) => ({ kind: 'block', type: 'java_ann', fields: { ANN: text },
    extraState: { k: 'ann', t: ['@', { f: 'ANN', l: '@' }] } }));

  // links(block) -> [[label, run]]: menu entries, filled in by the page.
  const api = { install, watch, checker, migrate, nameIn, addImport, TOOLBOX, ANNOTATIONS, plain, links: () => [] };
  if (node) module.exports = api;
  else root.JavaBlocks = api;
})(this);

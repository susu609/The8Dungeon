/*
 * Java code generator for the Forge 1.20.1 Blockly tool.
 *
 * Statement blocks add the imports they need to generator.imports_;
 * the class block prints them sorted at the top of the file.
 */
(function (root) {
  function javaString(s) {
    return '"' + s.replace(/\\/g, '\\\\').replace(/"/g, '\\"').replace(/\n/g, '\\n') + '"';
  }

  const API = typeof module !== 'undefined'
    ? require('./events-api.js') : root.FORGE_EVENT_API;

  function create(Blockly, EVENTS) {
    const java = new Blockly.CodeGenerator('Java');
    java.INDENT = '    ';

    java.init = function (workspace) {
      Blockly.CodeGenerator.prototype.init.call(this, workspace);
      this.imports_ = new Set();
      this.hasPlayer_ = true;
      this.depsAvail_ = new Set();
      this.depsUsed_ = new Set();
      this.helpers_ = new Map();
      this.loops_ = []; // loops and delayed tasks around the current block
      this.ended_ = new Set(); // blocks after which nothing runs
      this.vars_ = new Map();
      this.command_ = null; // the "run" of a command being printed
      this.inJava_ = false; // inside a method read from existing code
    };

    // Join a block with the blocks stacked below it.
    // With mark_ on, each block's code is wrapped as \u0001id\u0002...\u0003
    // so the page can find which text a block wrote.
    java.mark_ = false;
    // Field text: \u0004blockId:FIELD\u0005...\u0006 when marking.
    java.field_ = function (block, name, text) {
      return this.mark_
        ? '\u0004' + block.id + ':' + name + '\u0005' + text + '\u0006' : text;
    };
    java.scrub_ = function (block, code, thisOnly) {
      if (this.mark_ && code) {
        const nl = code.endsWith('\n') ? '\n' : '';
        code = '\u0001' + block.id + '\u0002' +
          code.slice(0, code.length - nl.length) + '\u0003' + nl;
      }
      const next = block.nextConnection && block.nextConnection.targetBlock();
      if (next && !thisOnly && this.ended_.has(block.id)) {
        return code + '// the blocks below never run\n'; // javac refuses them
      }
      return thisOnly || !next ? code : code + this.blockToCode(next);
    };

    const DEPS = ['entity', 'world', 'x', 'y', 'z'];
    const DEP_TYPE = {
      entity: ['net.minecraft.world.entity.Entity', 'Entity'],
      world: ['net.minecraft.world.level.LevelAccessor', 'LevelAccessor'],
      x: [null, 'double'], y: [null, 'double'], z: [null, 'double'],
    };
    const RET_IMPORT = {
      Entity: 'net.minecraft.world.entity.Entity',
      ItemStack: 'net.minecraft.world.item.ItemStack',
    };

    // prefixLines turns empty text into spaces.
    const pad = (code, by) => code && java.prefixLines(code, by);
    const members = (cls) => {
      const out = [];
      for (let m = cls.getInputTargetBlock('MEMBERS'); m; m = m.getNextBlock()) out.push(m);
      return out;
    };

    // Names of the members of a class and what its functions take.
    // taken: names of methods that are already there.
    java.members_ = function (list, taken) {
      // Functions first, until nothing changes, so a function may call one
      // defined below it: a call needs to know which deps it takes.
      this.functions_ = {};
      // Two members with one name: the later one gets a number.
      this.names_ = new Map();
      const used = new Set(taken);
      const give = (m, base) => {
        let n = base;
        for (let i = 2; used.has(n); i++) n = base + i;
        used.add(n);
        this.names_.set(m.id, n);
      };
      const fns = list.filter((m) => m.type === 'forge_function');
      for (const m of fns) {
        const name = m.getFieldValue('NAME');
        give(m, name);
        this.functions_[name] ??= { id: m.id, deps: [], ret: m.getFieldValue('RET') };
      }
      for (const m of list) {
        if (m.type === 'forge_command') this.commandNames_(m, give);
        if (m.type === 'forge_event_handler') give(m, EVENTS[m.getFieldValue('EVENT')].method);
      }
      for (let before = '', now = '-'; before !== now;) {
        before = now;
        fns.forEach((m) => this.blockToCode(m, true));
        now = JSON.stringify(this.functions_);
      }
    };

    java.forBlock['forge_class'] = function (block, gen) {
      const f = (n) => gen.field_(block, n, block.getFieldValue(n));
      const list = members(block);
      gen.members_(list, []);
      gen.events_ = [];
      const code = [];
      let noted = false; // annotation or comment: the next member follows directly
      for (const m of list) {
        let part = gen.blockToCode(m, true);
        if (!part) continue;
        if (m.type.startsWith('java_')) part = gen.prefixLines(part, gen.INDENT);
        if (noted) code[code.length - 1] += part;
        else code.push(part);
        noted = m.type === 'java_ann' || m.src_?.k === 'comment';
      }

      const ev = gen.events_;
      const modBus = ev.some((e) => e.modBus);
      const client = ev.length > 0 && ev.every((e) => e.client);
      if (ev.length) {
        gen.imports_.add('net.minecraftforge.fml.common.Mod');
        gen.imports_.add('net.susu609.the8dungeon.Susu609Mod');
      }
      if (client) gen.imports_.add('net.minecraftforge.api.distmarker.Dist');
      const opts = ['modid = Susu609Mod.MODID'];
      if (modBus) opts.push('bus = Mod.EventBusSubscriber.Bus.MOD');
      if (client) opts.push('value = Dist.CLIENT');
      let warn = '';
      if (modBus && ev.some((e) => !e.modBus)) {
        warn = '// Mixed buses: mod-bus and Forge-bus events need separate classes.\n';
      }
      if (!client && ev.some((e) => e.client)) {
        warn += '// Client-only events need their own class: this one crashes a dedicated server.\n';
      }
      const imports = [...gen.imports_].sort().map((i) => 'import ' + i + ';').join('\n');
      return 'package ' + f('PACKAGE') + ';\n\n' + (imports ? imports + '\n\n' : '') + warn +
        (ev.length ? '@Mod.EventBusSubscriber(' + opts.join(', ') + ')\n' : '') +
        'public final class ' + f('CLASS_NAME') + ' {\n' +
        code.concat([...gen.helpers_.values()].map((h) => gen.prefixLines(h, gen.INDENT)))
          .join('\n') + '}\n';
    };

    java.forBlock['forge_function'] = function (block, gen) {
      const name = block.getFieldValue('NAME');
      const ret = block.getFieldValue('RET');
      const i1 = gen.INDENT;
      gen.hasPlayer_ = false;
      gen.event_ = null;
      gen.depsAvail_ = new Set(DEPS);
      gen.depsUsed_ = new Set();
      gen.ret_ = ret;
      gen.collectVars_(block);
      const main = pad(gen.statementToCode(block, 'DO'), i1);
      let body = pad(gen.varLines_(), i1 + i1) + main;
      if (ret !== 'void' && !gen.ends_(block.getInputTargetBlock('DO'))) {
        const v = gen.mc_.typedInput(block, gen, 'RETURN', ret);
        body += i1 + i1 + 'return ' + v + ';\n';
      }
      const deps = DEPS.filter((d) => gen.depsUsed_.has(d));
      if (gen.functions_[name].id === block.id) gen.functions_[name].deps = deps;
      if (RET_IMPORT[ret]) gen.imports_.add(RET_IMPORT[ret]);
      const params = deps.map((d) => {
        if (DEP_TYPE[d][0]) gen.imports_.add(DEP_TYPE[d][0]);
        return DEP_TYPE[d][1] + ' ' + d;
      }).join(', ');
      return i1 + 'private static ' + gen.field_(block, 'RET', ret) + ' ' +
        gen.field_(block, 'NAME', gen.names_.get(block.id)) + '(' + params + ') {\n' + body + i1 + '}\n';
    };

    const call = (block, gen) => {
      const name = block.getFieldValue('NAME');
      const fn = gen.functions_?.[name];
      if (!fn) return { err: 'no function "' + name + '" in this class' };
      const missing = fn.deps.filter((d) => !gen.depsAvail_.has(d));
      if (missing.length) return { err: name + ' needs ' + missing.join(', ') };
      fn.deps.forEach((d) => gen.depsUsed_.add(d));
      return { code: gen.field_(block, 'NAME', name) + '(' + fn.deps.join(', ') + ')', fn };
    };
    java.forBlock['forge_call'] = function (block, gen) {
      const r = call(block, gen);
      return r.err ? '// call: ' + r.err + '\n' : r.code + ';\n';
    };
    java.forBlock['forge_call_value'] = function (block, gen) {
      const r = call(block, gen);
      const M = gen.mc_;
      const name = block.getFieldValue('NAME');
      const bad = (note) => [M.missing(block, gen, 'call: ' + note), 0];
      if (r.err) return bad(r.err);
      if (r.fn.ret === 'void') return bad(name + ' returns nothing');
      const want = M.wanted(block);
      const kind = M.JAVA_KIND[r.fn.ret];
      if (want && !want.includes(kind)) return bad(name + ' returns ' + kind + ', not ' + M.kindOf(want));
      return [M.tagFor([kind]) + r.code, 0];
    };

    // Where the event gives entity, world and a position. A block event is
    // about its block, not about the player who caused it.
    java.eventDeps_ = function (event, f) {
      const api = API[event.id] || {};
      const body3 = !event.player && (event.entity || api.e);
      // Inside existing code there is no local "player".
      const who = event.player ? (this.inJava_ ? event.player : 'player')
        : this.inJava_ ? (event.entity || 'event.getEntity()') : 'entity';
      const hasWho = !!(event.player || body3);
      const at = api.p ? ['getX()', 'getY()', 'getZ()'].map((c) => api.p + '.' + c)
        : hasWho ? ['getX()', 'getY()', 'getZ()'].map((c) => who + '.' + c)
          : api.v ? ['x', 'y', 'z'].map((c) => api.v + '.' + c) : null;
      const level = api.w || (hasWho ? who + '.level()' : null);
      return {
        entity: event.player ? 'Entity entity = ' + who + ';'
          : body3 && 'Entity entity = ' + f('EVENT', event.entity || 'event.getEntity()') + ';',
        world: level && 'LevelAccessor world = ' + level + ';',
        x: at && 'double x = ' + at[0] + ';',
        y: at && 'double y = ' + at[1] + ';',
        z: at && 'double z = ' + at[2] + ';',
      };
    };

    java.forBlock['forge_event_handler'] = function (block, gen) {
      const event = EVENTS[block.getFieldValue('EVENT')];
      const f = (n, t) => gen.field_(block, n, t);
      const i1 = gen.INDENT;
      const i2 = i1 + i1;
      gen.events_?.push(event);
      gen.event_ = event; // null inside functions, which get no event

      const DEP_LINES = gen.eventDeps_(event, f);
      const api = API[event.id] || {};
      const body3 = !event.player && (event.entity || api.e);
      const who = event.player ? 'player' : 'entity';
      const hasWho = !!(event.player || body3);
      const level = api.w || (hasWho ? who + '.level()' : null);
      gen.hasPlayer_ = !!event.player;
      gen.ret_ = 'void';
      gen.depsAvail_ = new Set(DEPS.filter((d) => DEP_LINES[d]));
      gen.depsUsed_ = new Set();
      gen.collectVars_(block);
      const main = pad(gen.statementToCode(block, 'DO'), i1);
      const vars = pad(gen.varLines_(), i2);
      const body = vars + (vars && main ? '\n' : '') + main;

      const lines = [];
      if (/^TickEvent/.test(event.type)) {
        // Ticks fire at the start and at the end; run once.
        lines.push('if (event.phase != TickEvent.Phase.END) return;');
      }
      if (/^PlayerInteractEvent\.(RightClick|EntityInteract)/.test(event.type)) {
        // Fired once per hand; run once.
        gen.imports_.add('net.minecraft.world.InteractionHand');
        lines.push('if (event.getHand() != InteractionHand.MAIN_HAND) return;');
      }
      const used = gen.depsUsed_;
      if (event.player) {
        const t = event.playerType || 'Player';
        gen.imports_.add(t === 'ServerPlayer'
          ? 'net.minecraft.server.level.ServerPlayer'
          : 'net.minecraft.world.entity.player.Player');
        lines.push(t + ' player = ' + f('EVENT', event.player) + ';');
      } else if (body3 && (!event.client || used.size)) {
        used.add('entity');
      }
      if (used.has('entity')) lines.push(DEP_LINES.entity);
      if (body3 && used.has('entity') && /^BlockEvent|MobGriefing/.test(event.type)) {
        lines.push('if (entity == null) return;');
      }
      if (!event.client && !event.modBus) {
        if (hasWho) lines.push('if (' + who + '.level().isClientSide()) return;');
        else if (level && !/getServer/.test(level)) {
          used.add('world');
        }
      }
      for (const d of DEPS.slice(1)) if (used.has(d)) lines.push(DEP_LINES[d]);
      if (!event.client && !hasWho && used.has('world') && !/getServer/.test(level)) {
        lines.push('if (world == null || world.isClientSide()) return;');
      }
      for (const d of DEPS) if (used.has(d) && DEP_TYPE[d][0]) gen.imports_.add(DEP_TYPE[d][0]);
      const pre = lines.map((l) => i2 + l + '\n').join('');
      gen.imports_.add(event.import);
      gen.imports_.add('net.minecraftforge.eventbus.api.SubscribeEvent');

      return i1 + '@SubscribeEvent\n' +
        i1 + 'public static void ' + f('EVENT', gen.names_.get(block.id)) + '(\n' +
        i2 + i1 + f('EVENT', event.type) + ' event\n' +
        i1 + ') {\n' +
        pre +
        (pre && body ? '\n' : '') + body +
        i1 + '}\n';
    };

    java.forBlock['forge_send_message'] = function (block, gen) {
      if (!gen.hasPlayer_ && !gen.depsAvail_.has('entity')) {
        return '// "send player": this event has no player\n';
      }
      gen.imports_.add('net.minecraft.network.chat.Component');
      const fn = gen.field_(block, 'MODE',
        block.getFieldValue('MODE') === 'KEY' ? 'translatable' : 'literal');
      const text = gen.field_(block, 'TEXT',
        javaString(block.getFieldValue('TEXT')));
      const send = 'player.sendSystemMessage(Component.' + fn + '(' + text + '));\n';
      if (gen.hasPlayer_) return send;
      // The entity may be a mob: only players get messages.
      gen.depsUsed_.add('entity');
      gen.imports_.add('net.minecraft.world.entity.player.Player');
      // Existing code may already have a "player".
      const name = gen.inJava_ ? 'reader' : 'player';
      return 'if (entity instanceof Player ' + name + ') {\n' + gen.INDENT +
        send.replace('player', name) + '}\n';
    };

    java.javaString = javaString;
    return java;
  }

  // One .java file per class block; loose blocks are reported, not printed.
  function generateFiles(java, workspace, mark) {
    java.mark_ = !!mark;
    const files = [];
    const loose = [];
    for (const top of workspace.getTopBlocks(true)) {
      if (top.type === 'java_class') {
        java.init(workspace);
        const code = java.blockToCode(top);
        java.finish('');
        files.push({
          path: (top.getFieldValue('PACKAGE') || '').replace(/\./g, '/') + '/' +
            /\b(?:class|interface|enum|record)\s+([\w$]+)|$/.exec(top.getFieldValue('HEAD'))[1] + '.java',
          code,
          view: true,
        });
        continue;
      }
      if (top.type !== 'forge_class') {
        loose.push(top.type);
        continue;
      }
      java.init(workspace);
      // No spaces at line ends, no double blank lines (looking past markers).
      const M = '((?:\\u0001[^\\u0002]*\\u0002|\\u0004[^\\u0005]*\\u0005|[\\u0003\\u0006])*)';
      const code = java.blockToCode(top)
        .replace(new RegExp('[ \\t]+' + M + '(?=\\n)', 'g'), '$1')
        .replace(new RegExp('\\{\\n' + M + '\\n', 'g'), '{\n$1')
        .replace(new RegExp('\\n' + M + '\\n' + M + '\\n', 'g'), '\n$1$2\n');
      java.finish('');
      // Markers moved out of the leading indent stay valid; the path
      // never contains them (fields only).
      files.push({
        path: top.getFieldValue('PACKAGE').replace(/\./g, '/') + '/' +
          top.getFieldValue('CLASS_NAME') + '.java',
        code,
      });
    }
    return { files, loose };
  }

  const api = { create, generateFiles, javaString };
  if (typeof module !== 'undefined') module.exports = api;
  else root.ForgeJava = api;
})(this);

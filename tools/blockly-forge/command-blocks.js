/*
 * Commands: a member block "command" that holds words, parameters and what
 * to run, and the blocks that read a parameter. The class gets a thin
 * RegisterCommandsEvent handler and one method for each "run" block, which
 * reads its parameters first; Minecraft shows the player what was wrong.
 * The parameter blocks are MCreator's; loaded after core-blocks.js.
 */
(function (root) {
  const BRIGADIER = 'com.mojang.brigadier.';
  const ARG = 'net.minecraft.commands.arguments.';
  const HUE = 280;

  // id: [label, what reads it, argument type, Java type, read, imports, note]
  const between = (fn, lowest) => (min, max) =>
    fn + '(' + (max !== '' ? (min || lowest) + ', ' + max : min) + ')';
  const text = (fn, cls) => ['StringArgumentType.' + fn + '()', cls || 'String', 'StringArgumentType.getString(%)',
    [BRIGADIER + 'arguments.StringArgumentType']];
  const entity = (fn, cls, get) => ['EntityArgument.' + fn + '()', cls, 'EntityArgument.' + get + '(%)',
    [ARG + 'EntityArgument', ...(cls.startsWith('Collection') ? ['java.util.Collection', 'net.minecraft.world.entity.Entity']
      : ['net.minecraft.world.entity.Entity'])]];
  const KINDS = {
    double: ['number', 'number', between('DoubleArgumentType.doubleArg', '-Double.MAX_VALUE'), 'double', 'DoubleArgumentType.getDouble(%)',
      [BRIGADIER + 'arguments.DoubleArgumentType'], '2.5'],
    int: ['whole number', 'number', between('IntegerArgumentType.integer', 'Integer.MIN_VALUE'), 'int', 'IntegerArgumentType.getInteger(%)',
      [BRIGADIER + 'arguments.IntegerArgumentType'], '3'],
    bool: ['logic', 'logic', 'BoolArgumentType.bool()', 'boolean', 'BoolArgumentType.getBool(%)',
      [BRIGADIER + 'arguments.BoolArgumentType'], 'true or false'],
    word: ['one word', 'string', ...text('word'), 'hello'],
    string: ['quoted text', 'string', ...text('string'), '"hello you"'],
    greedy: ['text to the end', 'string', ...text('greedyString'), 'hello you; nothing can come after it'],
    list: ['all words to the end', 'list', 'StringArgumentType.greedyString()', 'String[]',
      'StringArgumentType.getString(%).split(" ")', [BRIGADIER + 'arguments.StringArgumentType'], 'a b c; nothing can come after it'],
    message: ['chat message', 'message', 'MessageArgument.message()', 'String', 'MessageArgument.getMessage(%).getString()',
      [ARG + 'MessageArgument'], 'text where @p becomes a name; nothing can come after it'],
    player: ['player', 'entity', ...entity('player', 'Entity', 'getPlayer'), 'Steve or @p'],
    players: ['players', 'entities', ...entity('players', 'Collection<? extends Entity>', 'getPlayers'), '@a'],
    entity: ['entity', 'entity', ...entity('entity', 'Entity', 'getEntity'), '@e[limit=1]'],
    entities: ['entities', 'entities', ...entity('entities', 'Collection<? extends Entity>', 'getEntities'), '@e[type=zombie]'],
    pos: ['block position', 'pos', 'BlockPosArgument.blockPos()', 'BlockPos', 'BlockPosArgument.getLoadedBlockPos(%)',
      [ARG + 'coordinates.BlockPosArgument', 'net.minecraft.core.BlockPos'], '~ ~1 ~'],
    block: ['block', 'block', 'BlockStateArgument.block(event.getBuildContext())', 'BlockState',
      'BlockStateArgument.getBlock(%).getState()', [ARG + 'blocks.BlockStateArgument',
        'net.minecraft.world.level.block.state.BlockState'], 'minecraft:stone'],
    item: ['item', 'item', 'ItemArgument.item(event.getBuildContext())', 'ItemStack',
      'ItemArgument.getItem(%).createItemStack(1, false)', [ARG + 'item.ItemArgument', 'net.minecraft.world.item.ItemStack'],
      'minecraft:apple'],
    id: ['resource location', 'id', 'ResourceLocationArgument.id()', 'ResourceLocation', 'ResourceLocationArgument.getId(%)',
      [ARG + 'ResourceLocationArgument', 'net.minecraft.resources.ResourceLocation'], 'minecraft:overworld'],
  };

  // MCreator's blocks: [label, what they read, output, colour, code of the value]
  const pos = (axis) => [axis + ' of block position parameter', 'pos', 'Number', 230, (v) => '/*@int*/' + v + '.get' + axis + '()'];
  const GET = {
    number: ['number parameter', 'number', 'Number', 230, (v, kind) => (kind === 'int' ? '/*@int*/' : '') + v],
    string: ['text parameter', 'string', 'String', 160, (v) => v],
    message: ['message parameter', 'message', 'String', 160, (v) => v],
    logic: ['logic parameter', 'logic', 'Boolean', 210, (v) => v],
    entity: ['entity or player parameter', 'entity', 'Entity', 195, (v) => v],
    blockpos_x: pos('X'), blockpos_y: pos('Y'), blockpos_z: pos('Z'),
    blockstate: ['block parameter', 'block', 'MCItemBlock', 60, (v) => '/*@BlockState*/' + v],
    itemstack: ['item parameter', 'item', 'MCItem', 350, (v) => '/*@ItemStack*/' + v],
    resource_location: ['resource location parameter', 'id', 'String', 160, (v) => v + '.toString()'],
  };
  const PRE = 'mc_get_command_parameter_';

  // The parameters written before this block, nearest first.
  const paramsOf = (block) => {
    const out = [];
    for (let b = block?.getSurroundParent(); b; b = b.getSurroundParent()) if (b.type === 'cmd_argument') out.push(b);
    return out;
  };
  const kindOf = (b) => KINDS[b.getFieldValue('TYPE')];
  const LEVELS = [['everyone', '0'], ['operators', '2'], ['admins (level 3)', '3'], ['owner (level 4)', '4']];

  function defineBlocks(Blockly) {
    const LINK = { previousStatement: 'cmd', nextStatement: 'cmd', colour: HUE };
    Blockly.common.defineBlocksWithJsonArray([{
      type: 'forge_command',
      message0: 'command / %1 for %2 %3 %4',
      args0: [{ type: 'field_input', name: 'NAME', text: 'heal' },
        { type: 'field_dropdown', name: 'LEVEL', options: LEVELS }, { type: 'input_dummy' },
        { type: 'input_statement', name: 'BODY', check: 'cmd' }],
      previousStatement: 'member', nextStatement: 'member', colour: HUE,
      tooltip: 'A command players type in chat. Put "then word", "then parameter" and "run" blocks inside: each one there is one way to go on.',
    }, {
      type: 'cmd_literal', message0: 'then word %1 %2 %3',
      args0: [{ type: 'field_input', name: 'NAME', text: 'all' }, { type: 'input_dummy' },
        { type: 'input_statement', name: 'BODY', check: 'cmd' }],
      ...LINK, tooltip: 'A fixed word, like "add" in /xp add.',
    }, {
      type: 'cmd_run', message0: 'run %1 %2',
      args0: [{ type: 'input_dummy' }, { type: 'input_statement', name: 'DO' }],
      ...LINK, tooltip: 'What happens when the command ends here. Entity, x, y and z are those of who typed it.',
    }, {
      type: 'cmd_reply', message0: 'reply %1 %2 %3 %4',
      args0: [{ type: 'field_dropdown', name: 'KIND', options: [['success', 'OK'], ['error (red)', 'FAIL']] },
        { type: 'field_dropdown', name: 'MODE', options: [['translation key', 'KEY'], ['literal text (debug)', 'LITERAL']] },
        { type: 'field_input', name: 'TEXT', text: 'commands.susu609.heal.done' },
        { type: 'input_value', name: 'VALUE' }],
      previousStatement: null, nextStatement: null, inputsInline: true, colour: HUE,
      tooltip: 'Tells who typed the command. A value goes into %s of the translation, or after the literal text. Only inside "run".',
    }]);

    Blockly.Blocks['cmd_argument'] = {
      init() {
        const type = new Blockly.FieldDropdown(Object.entries(KINDS).map(([id, k]) => [k[0], id]));
        this.appendDummyInput().appendField('then').appendField(type, 'TYPE').appendField('parameter')
          .appendField(new Blockly.FieldTextInput('amount'), 'NAME');
        // An empty end is an open one.
        const bound = (v) => { const s = String(v).trim(); return s === '' || /^-?\d+(\.\d+)?$/.test(s) ? s : null; };
        this.appendDummyInput('RANGE').appendField('from').appendField(new Blockly.FieldTextInput('', bound), 'MIN')
          .appendField('to').appendField(new Blockly.FieldTextInput('', bound), 'MAX');
        this.appendStatementInput('BODY').setCheck('cmd');
        this.setPreviousStatement(true, 'cmd');
        this.setNextStatement(true, 'cmd');
        this.setColour(HUE);
        type.setValidator((v) => {
          this.getInput('RANGE').setVisible(KINDS[v]?.[1] === 'number');
          if (this.rendered) this.queueRender?.();
          return undefined;
        });
        this.setTooltip(() => 'Something the player fills in, like ' + kindOf(this)[6] +
          '. The "parameter" blocks inside "run" read it by its name.');
      },
    };

    // The list shows the parameters that are there; any stored name loads.
    class ParamDropdown extends Blockly.FieldDropdown {
      doClassValidation_(v) { return typeof v === 'string' && v ? v : null; }
      getOptions() { return super.getOptions(false); }
    }
    const param = (block, reads) => {
      const names = () => [...new Set(paramsOf(block).filter((b) => kindOf(b)[1] === reads).map((b) => b.getFieldValue('NAME')))];
      const field = new ParamDropdown(() => {
        const cur = block.getFieldValue('param') || 'name';
        const list = names();
        if (!list.includes(cur)) list.push(cur);
        return list.map((n) => [n, n]);
      });
      // Dropped into a command: take a parameter that is there.
      block.setOnChange(function (e) {
        if (e.type !== Blockly.Events.BLOCK_MOVE || this.isInFlyout || this.isInsertionMarker() || !e.recordUndo ||
          (e.blockId !== this.id && !this.getRootBlock().getDescendants(false).some((b) => b.id === e.blockId))) return;
        const list = names();
        if (list.length && !list.includes(this.getFieldValue('param'))) this.setFieldValue(list[0], 'param');
      });
      return field;
    };
    for (const [name, [label, reads, output, colour]] of Object.entries(GET)) {
      Blockly.Blocks[PRE + name] = {
        init() {
          this.appendDummyInput().appendField(label).appendField(param(this, reads), 'param');
          this.setOutput(true, output);
          this.setColour(colour);
          this.setTooltip('What was typed for this parameter. Only inside "run" of a command.');
        },
      };
    }
    Blockly.Blocks[PRE + 'entities_foreach'] = {
      init() {
        this.appendDummyInput().appendField('for each entity of parameter').appendField(param(this, 'entities'), 'param');
        this.appendValueInput('_placeholder').setCheck('Entity').appendField('as');
        this.appendStatementInput('foreach').appendField('do');
        this.setInputsInline(true);
        this.setPreviousStatement(true, null);
        this.setNextStatement(true, null);
        this.setColour(195);
        this.setTooltip('Runs once for every entity or player the player chose. Only inside "run" of a command.');
      },
    };

    const NAMES = {
      forge_command: (v) => (/^[\w.-]+$/.test(v) ? v.toLowerCase() : null),
      cmd_literal: (v) => (/^[\w.+-]+$/.test(v) ? v : null),
      cmd_argument: (v) => (/^[A-Za-z]\w*$/.test(v) ? v : null),
    };
    for (const [type, ok] of Object.entries(NAMES)) {
      const init = Blockly.Blocks[type].init;
      Blockly.Blocks[type].init = function () {
        init.call(this);
        this.getField('NAME').setValidator((v) => ok(String(v).trim().replace(/^\//, '')));
      };
    }
    // A renamed parameter takes the blocks that read it along.
    Blockly.Blocks['cmd_argument'].onchange = function (e) {
      if (e.type !== Blockly.Events.BLOCK_CHANGE || e.blockId !== this.id || e.name !== 'NAME' || !e.recordUndo) return;
      const group = Blockly.Events.getGroup();
      Blockly.Events.setGroup(e.group);
      for (const b of this.getInputTargetBlock('BODY')?.getDescendants(false) || []) {
        if (b.type.startsWith(PRE) && b.getFieldValue('param') === e.oldValue &&
          !paramsOf(b).some((p) => p.getFieldValue('NAME') === e.oldValue)) b.setFieldValue(e.newValue, 'param');
      }
      Blockly.Events.setGroup(group);
    };
  }

  const RESERVED = /^(event|player|entity|world|x|y|z|e|source|arguments|reader|\w*iterator\d*|projectileLevel|abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|package|private|protected|public|return|short|static|super|switch|synchronized|this|throw|throws|transient|try|void|volatile|while|true|false|null|var|record|yield)$/;
  const camel = (s) => s.split(/[^A-Za-z0-9]+/).filter(Boolean).map((w) => w[0].toUpperCase() + w.slice(1)).join('');

  function install(Blockly, java, EVENTS) {
    defineBlocks(Blockly);
    const M = java.mc_;
    const G = java.forBlock;
    const ORDER = 0;
    const kids = (b, name = 'BODY') => {
      const out = [];
      for (let k = b.getInputTargetBlock(name); k; k = k.getNextBlock()) out.push(k);
      return out;
    };
    // Its value goes into a lambda: variables in it need a box.
    const { isDelayed } = M;
    M.isDelayed = (t) => t === 'cmd_reply' || isDelayed(t);

    // Method names: runHealAmount for /heal <amount>.
    java.commandNames_ = function (command, give) {
      give(command, EVENTS.RegisterCommandsEvent.method);
      const walk = (b, path) => {
        for (const k of kids(b)) {
          if (k.type === 'cmd_run') give(k, 'run' + path);
          else if (k.getInput('BODY')) walk(k, path + camel(k.getFieldValue('NAME')));
        }
      };
      walk(command, camel(command.getFieldValue('NAME')));
    };

    const marked = (gen, b, code) => (gen.mark_ ? '\u0001' + b.id + '\u0002' + code + '\u0003' : code);

    G['forge_command'] = (command, gen) => {
      const i1 = gen.INDENT;
      const event = EVENTS.RegisterCommandsEvent;
      gen.events_?.push(event);
      for (const i of [event.import, 'net.minecraftforge.eventbus.api.SubscribeEvent', 'net.minecraft.commands.Commands']) gen.imports_.add(i);
      const runs = [];
      const name = (b) => gen.field_(b, 'NAME', java.javaString(b.getFieldValue('NAME')));
      const branch = (b, depth) => kids(b).map((k) => {
        const line = '\n' + i1.repeat(depth);
        if (k.type === 'cmd_run') {
          if (runs.some((r) => r.parent === b)) return ''; // only the first one counts
          runs.push({ parent: b, block: k });
          return line + '.executes(arguments -> ' + gen.names_.get(k.id) + '(arguments))';
        }
        if (k.type === 'cmd_literal') {
          return line + marked(gen, k, '.then(Commands.literal(' + name(k) + ')' + branch(k, depth + 1) + ')');
        }
        if (k.type !== 'cmd_argument') return '';
        const kind = kindOf(k);
        kind[5].filter((i) => /Argument(Type)?$/.test(i)).forEach((i) => gen.imports_.add(i));
        const type = typeof kind[2] === 'string' ? kind[2] : kind[2](...['MIN', 'MAX'].map((n) => {
          const v = k.getFieldValue(n) || '';
          return k.getFieldValue('TYPE') === 'int' && v ? String(Math.trunc(+v)) : v;
        }));
        return line + marked(gen, k, '.then(Commands.argument(' + name(k) + ', ' + gen.field_(k, 'TYPE', type) + ')' +
          branch(k, depth + 1) + ')');
      }).join('');
      const level = command.getFieldValue('LEVEL');
      const tree = 'event.getDispatcher().register(Commands.literal(' + name(command) + ')' +
        (level === '0' ? '' : '\n' + i1.repeat(4) + '.requires(source -> source.hasPermission(' +
          gen.field_(command, 'LEVEL', level) + '))') + branch(command, 4) + ');\n';
      return i1 + '@SubscribeEvent\n' + i1 + 'public static void ' + gen.names_.get(command.id) +
        '(RegisterCommandsEvent event) {\n' + i1 + i1 + tree + i1 + '}\n' +
        runs.map(({ block }) => '\n' + i1 + marked(gen, block, method(block, gen))).join('');
    };

    // One "run" as a method, first line without its indent.
    function method(run, gen) {
      const i1 = gen.INDENT;
      const i2 = i1 + i1;
      gen.imports_.add(BRIGADIER + 'context.CommandContext');
      gen.imports_.add('net.minecraft.commands.CommandSourceStack');
      gen.hasPlayer_ = false;
      gen.event_ = null;
      gen.ret_ = 'int';
      gen.depsAvail_ = new Set(['entity', 'world', 'x', 'y', 'z']);
      gen.depsUsed_ = new Set();
      gen.collectVars_(run);
      gen.command_ = { args: new Map(), source: false };
      const pad = (code, by) => code && gen.prefixLines(code, by); // it turns no text into spaces
      const main = pad(gen.statementToCode(run, 'DO'), i1);
      const vars = pad(gen.varLines_(), i2);
      const used = gen.depsUsed_;
      const { args, source } = gen.command_;
      gen.command_ = null;
      const lines = [];
      if (source || used.size) lines.push('CommandSourceStack source = arguments.getSource();');
      if (used.has('entity')) {
        gen.imports_.add('net.minecraft.world.entity.Entity');
        lines.push('Entity entity = source.getEntityOrException();');
      }
      if (used.has('world')) {
        gen.imports_.add('net.minecraft.world.level.LevelAccessor');
        lines.push('LevelAccessor world = source.getLevel();');
      }
      for (const d of ['x', 'y', 'z']) if (used.has(d)) lines.push('double ' + d + ' = source.getPosition().' + d + ';');
      for (const [block, local] of args) {
        const kind = kindOf(block);
        kind[5].forEach((i) => gen.imports_.add(i));
        lines.push(kind[3] + ' ' + local + ' = ' + kind[4].replace('%', () => 'arguments, ' +
          java.javaString(block.getFieldValue('NAME'))) + ';');
      }
      // Reading some parameters, or a missing entity, ends with a message.
      const throws = lines.some((l) => /OrException|EntityArgument|BlockPosArgument|MessageArgument|createItemStack/.test(l));
      if (throws) gen.imports_.add(BRIGADIER + 'exceptions.CommandSyntaxException');
      const pre = lines.map((l) => i2 + l + '\n').join('');
      const done = gen.ends_(run.getInputTargetBlock('DO')) ? '' : i2 + 'return 1;\n';
      return 'private static int ' + gen.names_.get(run.id) + '(CommandContext<CommandSourceStack> arguments)' +
        (throws ? ' throws CommandSyntaxException' : '') + ' {\n' + pre + (main && vars + main) + done + i1 + '}\n';
    }
    // Only inside a command; the parts are printed above.
    for (const t of ['cmd_literal', 'cmd_argument', 'cmd_run']) G[t] = () => '// only inside a command\n';

    // The local variable that holds the parameter this block reads.
    const local = (b, gen, reads) => {
      if (!gen.command_) return null;
      const from = paramsOf(b).find((p) => p.getFieldValue('NAME') === b.getFieldValue('param') && kindOf(p)[1] === reads);
      if (!from) return null;
      const { args } = gen.command_;
      if (!args.has(from)) {
        const name = from.getFieldValue('NAME');
        let v = name[0].toLowerCase() + name.slice(1);
        const taken = (n) => RESERVED.test(n) || [...args.values()].includes(n) || [...gen.vars_.values()].some((x) => x.name === n);
        if (taken(v)) v += 'Value';
        for (let i = 2, base = v; taken(v); i++) v = base + i;
        args.set(from, v);
      }
      return { name: args.get(from), kind: from.getFieldValue('TYPE') };
    };
    const lack = (b, gen) => 'command parameter ' + b.getFieldValue('param') + ': ' +
      (gen.command_ ? 'there is none of this kind here' : 'only inside "run" of a command');
    for (const [name, [, reads, , , code]] of Object.entries(GET)) {
      G[PRE + name] = (b, gen) => {
        const v = local(b, gen, reads);
        return [v ? code(gen.field_(b, 'param', v.name), v.kind) : M.missing(b, gen, lack(b, gen)), ORDER];
      };
    }
    G[PRE + 'entities_foreach'] = (b, gen) => {
      const v = local(b, gen, 'entities');
      if (!v) return '// ' + lack(b, gen) + '\n';
      const name = 'entityiterator' + (gen.loops_.some((l) => l.kind === 'entity') ? gen.loops_.length : '');
      gen.loops_.push({ kind: 'entity', name });
      const body = gen.statementToCode(b, 'foreach');
      gen.loops_.pop();
      return 'for (Entity ' + name + ' : ' + gen.field_(b, 'param', v.name) + ') {\n' + body + '}\n';
    };
    G['mc_get_command_parameters'] = (b, gen) => {
      const at = Math.max(0, Math.trunc(+b.getFieldValue('paramid') || 0));
      const from = gen.command_ && paramsOf(b).find((p) => kindOf(p)[1] === 'list');
      if (!from) return [M.missing(b, gen, 'needs an "all words to the end" parameter'), ORDER];
      // local() looks the parameter up by name.
      const v = local({ getFieldValue: () => from.getFieldValue('NAME'), getSurroundParent: () => b.getSurroundParent() }, gen, 'list');
      return ['(' + v.name + '.length > ' + at + ' ? ' + v.name + '[' + gen.field_(b, 'paramid', String(at)) + '] : "")', ORDER];
    };

    G['cmd_reply'] = (b, gen) => {
      if (!gen.command_) return '// reply: only inside "run" of a command\n';
      gen.command_.source = true;
      gen.imports_.add('net.minecraft.network.chat.Component');
      const kid = b.getInputTargetBlock('VALUE');
      const key = b.getFieldValue('MODE') === 'KEY';
      const kind = M.checkOf(kid)?.[0];
      let v = kid && M.unparen(gen.valueToCode(b, 'VALUE', 99)).replace(/\/\*@int\*\//g, '');
      if (kind === 'MCItem') v = M.fit(b, gen, 'VALUE', ['MCItem']) + '.getDisplayName()';
      else if (kind === 'MCItemBlock') v = M.fit(b, gen, 'VALUE', ['MCItemBlock']) + '.getBlock().getName()';
      else if (kind === 'Entity') v += '.getDisplayName()';
      const text = gen.field_(b, 'TEXT', java.javaString(b.getFieldValue('TEXT')));
      const shown = kid && /^(MCItem|MCItemBlock|Entity)$/.test(kind) && !key ? v + '.getString()' : v;
      const component = 'Component.' + gen.field_(b, 'MODE', key ? 'translatable' : 'literal') + '(' + text +
        (!v ? '' : key ? ', ' + v : ' + ' + (/^[\w.[\]]+(\(\))?$/.test(M.bare(shown)) ? shown : '(' + shown + ')')) + ')';
      return b.getFieldValue('KIND') === 'OK' ? 'source.sendSuccess(() -> ' + component + ', false);\n'
        : 'source.sendFailure(' + component + ');\n';
    };
  }

  // ---- toolbox ----

  const run = (first) => ({ block: { type: 'cmd_run', inputs: { DO: { block: first } } } });
  const block = (type, more) => ({ kind: 'block', type, ...more });
  const label = (text) => ({ kind: 'label', text });
  const TOOLBOX = [
    label('A command goes into a class, like an event'),
    block('forge_command', { fields: { LEVEL: '2' }, inputs: { BODY: { block: { type: 'cmd_argument', fields: { TYPE: 'double', NAME: 'amount', MIN: '0' },
      inputs: { BODY: run({ type: 'cmd_reply', fields: { TEXT: 'commands.susu609.heal.done' },
        inputs: { VALUE: { block: { type: PRE + 'number', fields: { param: 'amount' } } } } }) } } } } }),
    block('cmd_literal', { inputs: { BODY: { block: { type: 'cmd_run' } } } }),
    block('cmd_argument', { fields: { TYPE: 'player', NAME: 'target' }, inputs: { BODY: { block: { type: 'cmd_run' } } } }),
    block('cmd_run'),
    label('Inside "run"'),
    block('cmd_reply'),
    ...['number', 'string', 'message', 'logic', 'entity'].map((n) => block(PRE + n)),
    block(PRE + 'entities_foreach', { inputs: { _placeholder: { block: { type: 'entity_iterator', deletable: false, movable: false } } } }),
    ...['blockpos_x', 'blockpos_y', 'blockpos_z', 'blockstate', 'itemstack', 'resource_location'].map((n) => block(PRE + n)),
    block('mc_get_command_parameters'),
  ];

  const api = { install, TOOLBOX, KINDS, GET };
  if (typeof module !== 'undefined') module.exports = api;
  else root.CommandBlocks = api;
})(this);

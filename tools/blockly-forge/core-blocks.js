/*
 * The basic blocks MCreator generates natively (no template file): flow
 * control, logic, math, text, time, plus variables and event access.
 * Loaded after mc-blocks.js, whose helpers (gen.mc_) it uses.
 */
(function (root) {
  const node = typeof module !== 'undefined';
  const API = node ? require('./events-api.js') : root.FORGE_EVENT_API;

  // Variable and function value types: [label, id, Blockly check].
  const TYPES = [['number', 'double', 'Number'], ['logic', 'boolean', 'Boolean'],
    ['text', 'String', 'String'], ['entity', 'Entity', 'Entity'], ['item', 'ItemStack', 'MCItem']];
  const CHECK = Object.fromEntries(TYPES.map(([, id, c]) => [id, c]));
  const KIND_CHECK = { n: 'Number', b: 'Boolean', s: 'String', c: 'String', e: 'Entity',
    i: 'MCItem', k: 'MCItemBlock', d: 'DamageSource', f: 'Direction', v: 'Vector' };

  const JAVA_WORDS = new Set(('abstract assert boolean break byte case catch char class const ' +
    'continue default do double else enum extends final finally float for goto if implements ' +
    'import instanceof int interface long native new package private protected public return ' +
    'short static strictfp super switch synchronized this throw throws transient try void ' +
    'volatile while true false null var record yield').split(' '));
  // Names the generated methods already use.
  const TAKEN = new Set(['event', 'player', 'entity', 'world', 'x', 'y', 'z', 'e',
    'entityiterator', 'itemstackiterator', 'directioniterator', 'projectileLevel']);
  const RULES = {
    CLASS_NAME: (v) => /^[A-Za-z]\w*$/.test(v) && !JAVA_WORDS.has(v),
    PACKAGE: (v) => /^[A-Za-z]\w*(\.[A-Za-z]\w*)*$/.test(v) &&
      !v.split('.').some((p) => JAVA_WORDS.has(p)),
    NAME: (v) => /^[A-Za-z]\w*$/.test(v) && !JAVA_WORDS.has(v),
    VAR: (v) => /^[A-Za-z]\w*$/.test(v) && !JAVA_WORDS.has(v) && !TAKEN.has(v),
  };

  const value = (name, check) => ({ type: 'input_value', name, check: check || undefined });
  const drop = (name, options) => ({ type: 'field_dropdown', name, options });
  const same = (list) => list.map((o) => [o, o]);

  // [type, message, inputs, tooltip, java(args)] for blocks that only
  // combine their inputs. Inputs: N number, B logic, S text.
  const LETTER = { N: 'Number', B: 'Boolean', S: 'String' };
  const SIMPLE = {
    logic: [
      ['logic_negate', 'not %1', 'Boolean', { BOOL: 'B' }, '', (a) => '(!' + a.BOOL + ')'],
      ['text_binary_ops', '%1 = %2 (text)', 'Boolean', { A: 'S', B: 'S' }, 'Is the text the same?',
        (a) => a.A + '.equals(' + a.B + ')'],
    ],
    text: [
      ['text_length', 'length of %1', 'Number', { VALUE: 'S' }, '', (a) => '/*@int*/' + a.VALUE + '.length()'],
      ['text_new_line', 'new line', 'String', {}, '', () => '"\\n"'],
      ['text_index_of', 'index of %1 in %2 starting from %3', 'Number', { check: 'S', text: 'S', from: 'N' },
        'Counts from 0; -1 when not found.',
        (a) => '/*@int*/' + a.text + '.indexOf(' + a.check + ', ' + a.int('from') + ')'],
      ['text_is_empty', 'is text %1 empty', 'Boolean', { VALUE: 'S' }, '', (a) => a.VALUE + '.isEmpty()'],
      ['text_replace', 'replace %1 with %2 in %3', 'String', { what: 'S', with: 'S', text: 'S' }, '',
        (a) => a.text + '.replace(' + a.what + ', ' + a.with + ')'],
      ['text_replace_regex', 'replace matches of regex %1 with %2 in %3', 'String',
        { what: 'S', with: 'S', text: 'S' }, '',
        (a) => a.text + '.replaceAll(' + a.what + ', ' + a.with + ')'],
      ['text_substring_from', 'part of %1 from position %2', 'String', { text: 'S', from: 'N' },
        'Positions count from 0. A position past the end is an error in game.',
        (a) => a.text + '.substring(' + a.int('from') + ')'],
      ['text_substring', 'part of %1 from position %2 to position %3', 'String',
        { text: 'S', from: 'N', to: 'N' },
        'Positions count from 0; the "to" position is not included. A position past the end is an error in game.',
        (a) => a.text + '.substring(' + a.int('from') + ', ' + a.int('to') + ')'],
      ['text_contains', 'does %1 contain %2', 'Boolean', { text: 'S', contains: 'S' }, '',
        (a) => a.text + '.contains(' + a.contains + ')'],
      ['text_matches', 'does %1 match regex %2', 'Boolean', { text: 'S', contains: 'S' }, '',
        (a) => a.text + '.matches(' + a.contains + ')'],
      ['text_starts_with', 'does %1 start with %2', 'Boolean', { text: 'S', starts: 'S' }, '',
        (a) => a.text + '.startsWith(' + a.starts + ')'],
      ['text_ends_with', 'does %1 end with %2', 'Boolean', { text: 'S', ends: 'S' }, '',
        (a) => a.text + '.endsWith(' + a.ends + ')'],
      ['text_trim', 'trim %1', 'String', { TEXT: 'S' }, 'Removes spaces at both ends.', (a) => a.TEXT + '.strip()'],
      ['text_uppercase', 'uppercase %1', 'String', { TEXT: 'S' }, '',
        (a) => a.TEXT + '.toUpperCase(java.util.Locale.ENGLISH)'],
      ['text_lowercase', 'lowercase %1', 'String', { TEXT: 'S' }, '',
        (a) => a.TEXT + '.toLowerCase(java.util.Locale.ENGLISH)'],
      ['text_format_number', 'format number %1 as %2', 'String', { number: 'N', format: 'S' },
        'Pattern of java.text.DecimalFormat, e.g. ##.## for two decimals.',
        (a) => 'new java.text.DecimalFormat(' + a.format + ').format(' + a.double('number') + ')'],
    ],
    time: [
      ...[['seconds', 'seconds past the minute', 'SECOND'], ['minutes', 'minutes past the hour', 'MINUTE'],
        ['hours', 'hour of the day', 'HOUR_OF_DAY'],
        ['day_of_week', 'day of the week', 'DAY_OF_WEEK', '1 is Sunday, 7 is Saturday.'],
        ['week_of_year', 'week of the year', 'WEEK_OF_YEAR'],
        ['day_of_month', 'day of the month', 'DAY_OF_MONTH'],
        ['month', 'month', 'MONTH', '1 to 12.'], ['year', 'year', 'YEAR'],
      ].map(([t, label, f, tip]) => ['time_' + t, label, 'Number', {}, 'Real time of the computer. ' + (tip || ''),
        () => (f === 'MONTH' ? '(Calendar.getInstance().get(Calendar.MONTH) + 1)'
          : '/*@int*/Calendar.getInstance().get(Calendar.' + f + ')')]),
      ['time_as_string', 'time as text', 'String', {}, 'Real time of the computer.',
        () => 'Calendar.getInstance().getTime().toString()'],
      ['time_to_formatted_string', 'time as text in format %1', 'String', { format: 'S' },
        'Pattern of java.text.SimpleDateFormat, e.g. yyyy-MM-dd HH:mm.',
        (a) => 'new java.text.SimpleDateFormat(' + a.format + ').format(Calendar.getInstance().getTime())'],
    ],
  };
  const HUE = { logic: 210, text: 160, time: '#628c94', math: 230, flow: 120, vars: 150, advanced: 250 };

  const BIN = {
    logic_binary_ops: { EQ: '==', NEQ: '!=', AND: '&&', OR: '||', XOR: '^' },
    math_binary_ops: { EQ: '==', NEQ: '!=', LT: '<', LTE: '<=', GT: '>', GTE: '>=' },
  };
  const DUAL = { ADD: '+', MINUS: '-', MULTIPLY: '*', DIVIDE: '/', MOD: '%', BAND: '&', BOR: '|', BXOR: '^',
    POWER: 'pow', MIN: 'min', MAX: 'max', ATAN2: 'atan2', HYPOT: 'hypot' };
  const SINGLE = { ROOT: 'sqrt', CUBEROOT: 'cbrt', ABS: 'abs', LN: 'log', LOG10: 'log10', SIN: 'sin',
    COS: 'cos', TAN: 'tan', ASIN: 'asin', ACOS: 'acos', ATAN: 'atan', ROUND: 'round', ROUNDUP: 'ceil',
    ROUNDDOWN: 'floor', RAD2DEG: 'toDegrees', DEG2RAD: 'toRadians', SIGNUM: 'signum' };
  const CONST = { PI: 'Math.PI', E: 'Math.E', RANDOM: 'Math.random()',
    NORMAL: 'new java.util.Random().nextGaussian()', INFINITY: 'Double.POSITIVE_INFINITY',
    NINFINITY: 'Double.NEGATIVE_INFINITY', NAN: 'Double.NaN' };

  const eventOf = (block) => {
    for (let b = block; b; b = b.getSurroundParent()) {
      if (b.type === 'forge_event_handler') return b.getFieldValue('EVENT');
      if (b.type === 'forge_function') return null;
    }
    return null;
  };
  // getAmount() / setAmount / isWasDeath() -> "amount"
  const label = (m) => m.replace(/\(\)$/, '').replace(/^(get|set)(?=[A-Z])/, '')
    .replace(/([a-z])([A-Z])/g, '$1 $2').toLowerCase();

  const DEFS = [
    { type: 'controls_while', message0: 'while %1 do %2', args0: [value('BOOL', 'Boolean'),
      { type: 'input_statement', name: 'DO' }], previousStatement: null, nextStatement: null, colour: HUE.flow,
      inputsInline: true, tooltip: 'Repeats as long as the condition is true. A condition that never becomes false freezes the game.' },
    { type: 'controls_flow_statements', message0: '%1', args0: [drop('FLOW',
      [['break out of the loop', 'BREAK'], ['go on with the next round of the loop', 'CONTINUE']])],
      previousStatement: null, colour: HUE.flow, tooltip: 'Only inside a loop.' },
    { type: 'forge_return', message0: 'stop here, return %1', args0: [value('VALUE')], previousStatement: null,
      colour: HUE.flow, tooltip: 'Leaves the event or function. The value is used only in a function that returns one.' },
    { type: 'logic_ternary_op', message0: 'if %1 then %2 else %3', args0: [value('condition', 'Boolean'),
      value('THEN'), value('ELSE')], output: null, inputsInline: true, colour: HUE.flow,
      tooltip: 'Gives one of two values. Both must be of the same kind.' },
    { type: 'logic_binary_ops', message0: '%1 %2 %3', args0: [value('A', 'Boolean'),
      drop('OP', [['=', 'EQ'], ['≠', 'NEQ'], ['and', 'AND'], ['or', 'OR'], ['xor', 'XOR']]),
      value('B', 'Boolean')], output: 'Boolean', inputsInline: true, colour: HUE.logic },
    { type: 'math_binary_ops', message0: '%1 %2 %3', args0: [value('A', 'Number'),
      drop('OP', [['=', 'EQ'], ['≠', 'NEQ'], ['<', 'LT'], ['≤', 'LTE'], ['>', 'GT'], ['≥', 'GTE']]),
      value('B', 'Number')], output: 'Boolean', inputsInline: true, colour: HUE.logic },
    { type: 'logic_null_comparison', message0: '%1 %2 nothing (null)', args0: [
      value('value', ['Entity', 'DamageSource', 'Direction', 'ProjectileEntity', 'Vector']),
      drop('OP', [['is', 'EQ'], ['is not', 'NEQ']])], output: 'Boolean', inputsInline: true, colour: HUE.advanced },
    { type: 'math_dual_ops', message0: '%1 %2 %3', args0: [value('A', 'Number'),
      drop('OP', [['+', 'ADD'], ['-', 'MINUS'], ['×', 'MULTIPLY'], ['÷', 'DIVIDE'], ['mod', 'MOD'],
        ['^ (power)', 'POWER'], ['min', 'MIN'], ['max', 'MAX'], ['atan2', 'ATAN2'], ['hypot', 'HYPOT'],
        ['bit and', 'BAND'], ['bit or', 'BOR'], ['bit xor', 'BXOR']]), value('B', 'Number')],
      output: 'Number', inputsInline: true, colour: HUE.math },
    { type: 'math_singular_ops', message0: '%1 %2', args0: [drop('OP', [['square root', 'ROOT'],
      ['cube root', 'CUBEROOT'], ['absolute', 'ABS'], ['round', 'ROUND'], ['round up', 'ROUNDUP'],
      ['round down', 'ROUNDDOWN'], ['sign', 'SIGNUM'], ['ln', 'LN'], ['log10', 'LOG10'], ['sin', 'SIN'],
      ['cos', 'COS'], ['tan', 'TAN'], ['asin', 'ASIN'], ['acos', 'ACOS'], ['atan', 'ATAN'],
      ['radians to degrees', 'RAD2DEG'], ['degrees to radians', 'DEG2RAD']]), value('NUM', 'Number')],
      output: 'Number', inputsInline: true, colour: HUE.math, tooltip: 'sin, cos and tan take radians.' },
    { type: 'math_java_constants', message0: '%1', args0: [drop('CONSTANT', [['π', 'PI'], ['e', 'E'],
      ['random 0 to 1', 'RANDOM'], ['random, normal distribution', 'NORMAL'], ['∞', 'INFINITY'],
      ['-∞', 'NINFINITY'], ['not a number', 'NAN']])], output: 'Number', colour: HUE.math },
    { type: 'math_from_text', message0: 'number from text %1', args0: [value('NUMTEXT', 'String')],
      output: 'Number', colour: HUE.math, tooltip: '0 when the text is not a number.' },
    { type: 'forge_var_set', message0: 'set %1 %2 to %3', args0: [drop('TYPE', TYPES.map(([l, id]) => [l, id])),
      { type: 'field_input', name: 'VAR', text: 'count' }, value('VALUE')], previousStatement: null,
      nextStatement: null, inputsInline: true, colour: HUE.vars,
      tooltip: 'A variable of this event or function only: it starts empty (0, false, "") on every run. To keep a value, use the NBT blocks of an entity, item or block.' },
    { type: 'forge_var_change', message0: 'change number %1 by %2', args0: [
      { type: 'field_input', name: 'VAR', text: 'count' }, value('VALUE', 'Number')], previousStatement: null,
      nextStatement: null, inputsInline: true, colour: HUE.vars },
    { type: 'forge_var_get', message0: '%1 %2', args0: [drop('TYPE', TYPES.map(([l, id]) => [l, id])),
      { type: 'field_input', name: 'VAR', text: 'count' }], output: null, colour: HUE.vars,
      tooltip: 'The value of a variable of this event or function.' },
    { type: 'cancel_event', message0: 'cancel this event', previousStatement: null, nextStatement: null,
      colour: HUE.advanced, tooltip: 'Stops what the event was about to do. Only events that can be cancelled.' },
    { type: 'set_event_result', message0: 'set result of this event to %1', args0: [drop('result',
      same(['DEFAULT', 'ALLOW', 'DENY']))], previousStatement: null, nextStatement: null, colour: HUE.advanced,
      tooltip: 'Only events that have a result.' },
    { type: 'java_code', message0: 'Java code %1', args0: [{ type: 'field_input', name: 'CODE', text: '' }],
      previousStatement: null, nextStatement: null, colour: HUE.advanced,
      tooltip: 'Written as is. You can use event, and entity, world, x, y, z when the event has them.' },
    { type: 'java_code_get', message0: 'Java value %1', args0: [{ type: 'field_input', name: 'CODE', text: '' }],
      output: null, colour: HUE.advanced, tooltip: 'A Java expression, written as is.' },
  ];
  for (const [group, list] of Object.entries(SIMPLE)) {
    for (const [type, message0, output, args, tooltip] of list) {
      DEFS.push({ type, message0, args0: Object.entries(args).map(([n, t]) => value(n, LETTER[t])),
        output, colour: HUE[group], tooltip, inputsInline: true });
    }
  }

  function defineEventValues(Blockly) {
    // Options follow the event around the block; any stored member loads.
    class MemberDropdown extends Blockly.FieldDropdown {
      doClassValidation_(v) { return v; }
      getOptions() { return super.getOptions(false); }
    }
    const make = (type, side, first, build) => {
      Blockly.Blocks[type] = {
        init() {
          const field = new MemberDropdown(() => {
            const cur = this.getFieldValue('MEMBER');
            const members = API[eventOf(this)]?.[side] || {};
            const opts = Object.keys(members).map((m) => [label(m), m]);
            if (cur && !members[cur]) opts.unshift([label(cur), cur]);
            return opts.length ? opts : [[label(first), first]];
          }, (v) => { this.setKind_(v); return undefined; });
          build(this, field);
          this.setColour(HUE.advanced);
          this.kind_ = '';
          field.setValue(first);
          this.setKind_(first);
        },
        // The member's type decides what fits; outside an event anything does.
        setKind_(v) {
          this.applyKind_(API[eventOf(this)]?.[side]?.[v]);
        },
        // Dropped into an event that lacks the member, or a slot of another
        // kind: take the first member that fits, if there is one.
        settle_() {
          const members = API[eventOf(this)]?.[side];
          if (!members) return;
          const slot = this.outputConnection?.targetConnection?.getCheck();
          const fits = (m) => members[m] && (!slot || slot.includes(KIND_CHECK[members[m]]));
          if (fits(this.getFieldValue('MEMBER'))) return;
          const m = Object.keys(members).find(fits);
          if (m) this.setFieldValue(m, 'MEMBER');
        },
        onchange(e) {
          if (e.type !== Blockly.Events.BLOCK_MOVE && e.type !== Blockly.Events.BLOCK_CHANGE &&
            e.type !== Blockly.Events.BLOCK_CREATE) return;
          if (this.isInFlyout || this.isInsertionMarker()) return;
          if (e.type === Blockly.Events.BLOCK_MOVE && e.blockId === this.id) this.settle_();
          this.setKind_(this.getFieldValue('MEMBER'));
        },
      };
      return Blockly.Blocks[type];
    };
    make('forge_event_get', 'g', 'getEntity()', (b, field) => {
      b.appendDummyInput().appendField('event').appendField(field, 'MEMBER');
      b.setOutput(true, null);
      b.setTooltip('A value this event carries, e.g. the damage amount. The list follows the event the block is in.');
    }).applyKind_ = function (k) { this.outputConnection.setCheck(KIND_CHECK[k] || null); };
    make('forge_event_set', 's', 'setAmount', (b, field) => {
      b.appendValueInput('VALUE').appendField('set event').appendField(field, 'MEMBER').appendField('to');
      b.setPreviousStatement(true, null);
      b.setNextStatement(true, null);
      b.setInputsInline(true);
      b.setTooltip('Changes a value of this event, e.g. the damage amount. The list follows the event the block is in.');
    }).applyKind_ = function (k) {
      this.getInput('VALUE').connection.setCheck(k ? KIND_CHECK[k] || 'Number' : null);
    };
  }

  function install(Blockly, java) {
    const ORDER = 0;
    DEFS.forEach((d) => { delete Blockly.Blocks[d.type]; });
    Blockly.common.defineBlocksWithJsonArray(DEFS);
    defineEventValues(Blockly);

    // Refuse names Java would refuse, and keep input types in step.
    const extend = (type, extra) => {
      const init = Blockly.Blocks[type].init;
      Blockly.Blocks[type].init = function () { init.call(this); extra(this); };
    };
    const names = (b) => {
      for (const [f, ok] of Object.entries(RULES)) {
        b.getField(f)?.setValidator((v) => ok(v.trim()) ? v.trim() : null);
      }
    };
    const typeDrives = (field, apply) => (b) => {
      b.getField(field).setValidator((v) => { apply(b, CHECK[v] || null); return undefined; });
      apply(b, CHECK[b.getFieldValue(field)] || null);
    };
    ['forge_class', 'forge_function', 'forge_call', 'forge_call_value', 'forge_var_set',
      'forge_var_change', 'forge_var_get'].forEach((t) => extend(t, names));
    // Set after loading, not while: an old save may hold a wrong kind here,
    // which then falls out of the slot instead of stopping the load.
    Blockly.Blocks['forge_function'].onchange = function (e) {
      if (this.isInFlyout || (e.blockId !== this.id && !(e.ids || []).includes(this.id))) return;
      this.getInput('RETURN').connection.setCheck(CHECK[this.getFieldValue('RET')] || null);
    };
    extend('forge_var_set', typeDrives('TYPE', (b, c) => b.getInput('VALUE').connection.setCheck(c)));
    extend('forge_var_get', typeDrives('TYPE', (b, c) => b.outputConnection.setCheck(c)));

    const G = java.forBlock;
    const M = java.mc_; // helpers from mc-blocks.js

    // ---- flow ----

    // Did code after this chain of blocks become unreachable?
    const ends = (first) => {
      for (let b = first; b; b = b.getNextBlock()) if (java.ended_.has(b.id)) return true;
      return false;
    };
    java.ends_ = ends;
    const isConstant = (c) => !/[A-Za-z_]/.test(M.bare(c)
      .replace(/"(?:[^"\\]|\\.)*"/g, '').replace(/\/\*.*?\*\//g, '').replace(/\b(true|false)\b|\d[dDfFL]\b/g, ''));
    const cond = (b, gen, name) => M.unparen(M.input(b, gen, name));

    G['controls_if'] = (b, gen) => {
      let code = '';
      let all = !!b.getInput('ELSE');
      for (let n = 0; b.getInput('IF' + n); n++) {
        code += (n ? ' else if (' : 'if (') + cond(b, gen, 'IF' + n) + ') {\n' +
          gen.statementToCode(b, 'DO' + n) + '}';
        all = all && ends(b.getInputTargetBlock('DO' + n));
      }
      if (b.getInput('ELSE')) {
        code += ' else {\n' + gen.statementToCode(b, 'ELSE') + '}';
        all = all && ends(b.getInputTargetBlock('ELSE'));
      }
      if (all) gen.ended_.add(b.id);
      return code + '\n';
    };
    const loop = (b, gen, input) => {
      gen.loops_.push({ kind: 'plain' });
      const body = gen.statementToCode(b, input);
      gen.loops_.pop();
      return body;
    };
    G['controls_repeat_ext'] = (b, gen) => {
      const i = 'i' + gen.loops_.length;
      const n = M.cast(M.input(b, gen, 'TIMES'), 'int');
      return 'for (int _' + i + ' = 0; _' + i + ' < ' + n + '; _' + i + '++) {\n' + loop(b, gen, 'DO') + '}\n';
    };
    G['controls_while'] = (b, gen) => {
      const c = cond(b, gen, 'BOOL');
      // javac rejects code after while (true) and inside while (false).
      return 'while (' + (isConstant(c) ? 'Boolean.valueOf(' + c + ')' : c) + ') {\n' + loop(b, gen, 'DO') + '}\n';
    };
    G['controls_flow_statements'] = (b, gen) => {
      const word = b.getFieldValue('FLOW').toLowerCase();
      const near = gen.loops_[gen.loops_.length - 1];
      if (!near || near.kind === 'wait') return '// ' + word + ': not inside a loop\n';
      gen.ended_.add(b.id);
      return word + ';\n';
    };
    G['forge_return'] = (b, gen) => {
      gen.ended_.add(b.id);
      const later = gen.loops_.some((l) => l.kind === 'wait');
      if (!gen.ret_ || gen.ret_ === 'void' || later) return 'return;\n';
      if (gen.ret_ === 'int') return 'return 1;\n'; // a command worked
      return 'return ' + M.typedInput(b, gen, 'VALUE', gen.ret_) + ';\n';
    };

    // ---- logic, math, text, time ----

    for (const [type, , , args, , code] of Object.values(SIMPLE).flat()) {
      G[type] = (b, gen) => {
        const a = { int: (n) => M.cast(a[n], 'int'), double: (n) => M.cast(a[n], 'double') };
        for (const n of Object.keys(args)) a[n] = M.input(b, gen, n);
        const out = code(a);
        if (out.includes('Calendar.')) gen.imports_.add('java.util.Calendar');
        return [out, ORDER];
      };
    }
    for (const [type, ops] of Object.entries(BIN)) {
      G[type] = (b, gen) => ['(' + M.input(b, gen, 'A') + ' ' + ops[b.getFieldValue('OP')] + ' ' +
        M.input(b, gen, 'B') + ')', ORDER];
    }
    G['logic_null_comparison'] = (b, gen) => ['(' + M.input(b, gen, 'value') +
      (b.getFieldValue('OP') === 'EQ' ? ' == null)' : ' != null)'), ORDER];
    G['math_dual_ops'] = (b, gen) => {
      const op = b.getFieldValue('OP');
      const [x, y] = [M.input(b, gen, 'A'), M.input(b, gen, 'B')];
      const sym = DUAL[op];
      if (/^\w+$/.test(sym)) return ['Math.' + sym + '(' + x + ', ' + y + ')', ORDER];
      if (/[&|^]/.test(sym)) return ['(' + M.cast(x, 'int') + ' ' + sym + ' ' + M.cast(y, 'int') + ')', ORDER];
      // 1 / 2 is 0 in Java: divide as double.
      return ['(' + (op === 'DIVIDE' ? M.cast(x, 'double') : x) + ' ' + sym + ' ' + y + ')', ORDER];
    };
    G['math_singular_ops'] = (b, gen) =>
      ['Math.' + SINGLE[b.getFieldValue('OP')] + '(' + M.unparen(M.input(b, gen, 'NUM')) + ')', ORDER];
    G['math_java_constants'] = (b) => [CONST[b.getFieldValue('CONSTANT')], ORDER];
    G['math_from_text'] = (b, gen) => {
      gen.helpers_.set('numberFromText', 'private static double numberFromText(String text) {\n' +
        '    try {\n        return Double.parseDouble(text.trim());\n' +
        '    } catch (NumberFormatException notANumber) {\n        return 0;\n    }\n}\n');
      return ['numberFromText(' + M.input(b, gen, 'NUMTEXT') + ')', ORDER];
    };
    G['text_join'] = (b, gen) => {
      const parts = [];
      for (let n = 0; b.getInput('ADD' + n); n++) {
        const v = gen.valueToCode(b, 'ADD' + n, 99);
        if (v) parts.push(v);
      }
      return parts.length ? ['("" + ' + parts.join(' + ') + ')', ORDER] : ['""', ORDER];
    };
    // Both sides take the kind the place around the block wants.
    G['logic_ternary_op'] = (b, gen) => {
      const c = M.input(b, gen, 'condition');
      const want = M.wanted(b) || M.leaf(b) || ['String'];
      const side = (n) => M.fit(b, gen, n, want);
      return [M.tagFor(want) + '(' + c + ' ? ' + side('THEN') + ' : ' + side('ELSE') + ')', ORDER];
    };

    // ---- variables ----

    const slot = (b, gen, type) => {
      const name = b.getFieldValue('VAR');
      const v = gen.vars_.get(name + ':' + type);
      if (!v) return name; // cannot happen: collected before the body
      return gen.field_(b, 'VAR', v.name) + (v.boxed ? '[0]' : '');
    };
    const START = { double: '0', boolean: 'false', String: '""', Entity: 'null', ItemStack: 'ItemStack.EMPTY' };
    // The blocks inside owner, without the ones stacked below it.
    java.inside_ = (owner) => owner.getChildren(false).filter((c) => c !== owner.getNextBlock())
      .flatMap((c) => c.getDescendants(false));
    // Every variable below an event or function, declared at its top. One that
    // is used in delayed code goes in an array, since lambdas need that.
    java.collectVars_ = function (owner) {
      this.vars_ = new Map();
      for (const b of java.inside_(owner)) {
        if (!/^forge_var_/.test(b.type)) continue;
        const type = b.type === 'forge_var_change' ? 'double' : b.getFieldValue('TYPE');
        const name = b.getFieldValue('VAR');
        const key = name + ':' + type;
        const v = this.vars_.get(key) || { type, boxed: false,
          name: [...this.vars_.keys()].some((k) => k.startsWith(name + ':')) ? name + 'As' + type[0].toUpperCase() + type.slice(1) : name };
        for (let p = b.getSurroundParent(); p && p !== owner; p = p.getSurroundParent()) {
          if (M.isDelayed(p.type)) v.boxed = true;
        }
        this.vars_.set(key, v);
      }
    };
    java.varLines_ = function () {
      return [...this.vars_.values()].map((v) => {
        if (v.type === 'Entity') this.imports_.add('net.minecraft.world.entity.Entity');
        if (v.type === 'ItemStack') this.imports_.add('net.minecraft.world.item.ItemStack');
        return v.type + (v.boxed ? '[] ' : ' ') + v.name + ' = ' +
          (v.boxed ? '{' + START[v.type] + '}' : START[v.type]) + ';\n';
      }).join('');
    };
    G['forge_var_set'] = (b, gen) => {
      const t = b.getFieldValue('TYPE');
      return slot(b, gen, t) + ' = ' + M.unparen(M.typedInput(b, gen, 'VALUE', t)) + ';\n';
    };
    G['forge_var_change'] = (b, gen) =>
      slot(b, gen, 'double') + ' += ' + M.unparen(M.input(b, gen, 'VALUE')) + ';\n';
    G['forge_var_get'] = (b, gen) => {
      const t = b.getFieldValue('TYPE');
      return [(t === 'ItemStack' ? '/*@ItemStack*/' : '') + slot(b, gen, t), ORDER];
    };

    // ---- the event itself ----

    const noEvent = (gen, what) => '// ' + what + (gen.event_ ? ': ' + gen.event_.type + ' does not support it\n'
      : ': a function has no event; use it directly in the event\n');
    G['cancel_event'] = (b, gen) => {
      if (!gen.event_?.cancelable) return noEvent(gen, 'cancel');
      let code = 'event.setCanceled(true);\n';
      if (/^PlayerInteractEvent\.(RightClick|EntityInteract)/.test(gen.event_.type)) {
        // Without this the off hand is tried next (same as MCreator).
        gen.imports_.add('net.minecraft.world.InteractionResult');
        code += 'event.setCancellationResult(InteractionResult.FAIL);\n';
      }
      return code;
    };
    G['set_event_result'] = (b, gen) => {
      if (!gen.event_?.hasResult) return noEvent(gen, 'set result');
      gen.imports_.add('net.minecraftforge.eventbus.api.Event');
      return 'event.setResult(Event.Result.' + b.getFieldValue('result') + ');\n';
    };
    const member = (b, gen, side) => gen.event_ && API[gen.event_.id]?.[side]?.[b.getFieldValue('MEMBER')];
    G['forge_event_get'] = (b, gen) => {
      const m = b.getFieldValue('MEMBER');
      const k = member(b, gen, 'g');
      if (!k) {
        return [M.missing(b, gen, 'event ' + label(m) + ': ' +
          (gen.event_ ? gen.event_.type + ' has no such value' : 'a function has no event')), ORDER];
      }
      const want = M.wanted(b);
      if (want && !want.includes(KIND_CHECK[k]) && !(k === 'k' && want.includes('MCItem'))) {
        return [M.missing(b, gen, 'event ' + label(m) + ' is ' + KIND_CHECK[k] + ', not ' + want[0]), ORDER];
      }
      const code = 'event.' + gen.field_(b, 'MEMBER', m) + (k === 'c' ? '.getString()' : '');
      if (k === 'e') {
        gen.imports_.add('net.minecraft.world.entity.Entity');
        return ['((Entity) ' + code + ')', ORDER];
      }
      return [M.tagFor([KIND_CHECK[k]]) + code, ORDER];
    };
    G['forge_event_set'] = (b, gen) => {
      const m = b.getFieldValue('MEMBER');
      const k = member(b, gen, 's');
      if (!k) return noEvent(gen, 'set event ' + label(m));
      let v = M.fit(b, gen, 'VALUE', [KIND_CHECK[k] || 'Number']);
      if (!KIND_CHECK[k]) v = k === 'double' ? v : M.cast(v, k);
      if (k === 'c') {
        gen.imports_.add('net.minecraft.network.chat.Component');
        v = 'Component.literal(' + v + ')';
      }
      return 'event.' + gen.field_(b, 'MEMBER', m) + '(' + M.unparen(v) + ');\n';
    };
    G['java_code'] = (b, gen) => {
      const c = b.getFieldValue('CODE').trim();
      if (!c) return '';
      gen.ownImports_?.(b);
      return M.use(gen, c) || (/[;}]$/.test(c) ? c : c + ';') + '\n';
    };
    G['java_code_get'] = (b, gen) => {
      const c = b.getFieldValue('CODE').trim();
      gen.ownImports_?.(b);
      const err = c ? M.use(gen, c) : 'empty';
      return [err ? M.missing(b, gen, 'Java value ' + err.replace(/^\/\/ |\n$/g, '')) : '(' + c + ')', ORDER];
    };
  }

  // Toolbox entries, in MCreator's order.
  const n = (v) => ({ shadow: { type: 'math_number', fields: { NUM: v } } });
  const t = (v) => ({ shadow: { type: 'text', fields: { TEXT: v } } });
  const yes = { shadow: { type: 'logic_boolean', fields: { BOOL: 'TRUE' } } };
  const bl = (type, inputs, more) => ({ kind: 'block', type, inputs, ...more });
  const simple = (group) => SIMPLE[group].map(([type, , , args]) => bl(type, Object.fromEntries(
    Object.entries(args).map(([k, l]) => [k, l === 'N' ? n(0) : l === 'S' ? t({ format: type === 'time_to_formatted_string'
      ? 'yyyy-MM-dd' : '##.##' }[k] || '') : yes]))));
  const TOOLBOX = {
    flow: [bl('controls_if'), bl('controls_if', undefined, { extraState: { hasElse: true } }),
      bl('controls_if', undefined, { extraState: { elseIfCount: 1 } }), bl('logic_ternary_op'),
      bl('controls_repeat_ext', { TIMES: n(10) }), bl('controls_while'), bl('controls_flow_statements'),
      bl('forge_return')],
    logic: [bl('logic_boolean'), simple('logic')[0], bl('logic_binary_ops', { A: yes, B: yes }),
      bl('math_binary_ops', { A: n(0), B: n(0) }), simple('logic')[1]],
    math: [bl('math_number'), bl('math_java_constants'), bl('math_dual_ops', { A: n(1), B: n(1) }),
      bl('math_singular_ops', { NUM: n(9) }), bl('math_from_text', { NUMTEXT: t('12') })],
    text: [bl('text'), bl('text_join', { ADD0: t(''), ADD1: t('') }), ...simple('text')],
    time: simple('time'),
    vars: [bl('forge_var_set', { VALUE: n(0) }), bl('forge_var_change', { VALUE: n(1) }), bl('forge_var_get')],
    advanced: [bl('cancel_event'), bl('set_event_result'), bl('forge_event_get'),
      bl('forge_event_set', { VALUE: n(0) }), bl('java_code'), bl('java_code_get'),
      bl('logic_null_comparison'), bl('entity_none')],
    components: ['coord_x', 'coord_y', 'coord_z', 'mcitem_allblocks', 'mcitem_all', 'entity_from_deps',
      'source_entity_from_deps', 'immediate_source_entity_from_deps', 'entity_iterator',
      'mc_itemstack_iterator', 'mc_direction_iterator', 'damagesource_from_deps', 'direction_constant',
      'direction_from_deps'].map((x) => bl(x)),
  };

  const api = { install, TOOLBOX, CHECK, DEFS };
  if (node) module.exports = api;
  else root.CoreBlocks = api;
})(this);

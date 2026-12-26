/*
 * Block definitions for the Forge 1.20.1 Blockly tool.
 *
 * EVENTS comes from events-data.js (every Forge event class). Each event
 * says how to get its Player or Entity, if it has one, so action blocks
 * can use a local variable named "player".
 * Works in the browser (globals) and in Node (require).
 */
(function (root) {
  const ROWS = typeof module !== 'undefined'
    ? require('./events-data.js') : root.FORGE_EVENT_ROWS;

  const CATEGORIES = [
    ['Player', 'player'],
    ['Living entity', 'living'],
    ['Entity', 'entity'],
    ['Level and blocks', 'level'],
    ['Server', 'server'],
    ['Mod setup (mod bus)', 'mod'],
    ['Client only', 'client'],
    ['Other', 'other'],
  ];

  const EVENTS = {};
  for (const [type, imp, category, player, playerType, entity, entityType,
    flags, doc] of ROWS) {
    const simple = type.split('.').pop().replace(/Event$/, '') || 'Event';
    EVENTS[type.replace(/\./g, '_')] = {
      id: type.replace(/\./g, '_'), type, import: imp, category, doc,
      player, playerType, entity, entityType,
      cancelable: flags.includes('c'),
      hasResult: flags.includes('r'),
      modBus: flags.includes('m'),
      client: flags.includes('k'),
      method: 'on' + simple,
    };
  }

  // Ids used by the first version of the page.
  const LEGACY = {
    LOGGED_IN: 'PlayerEvent_PlayerLoggedInEvent',
    RESPAWN: 'PlayerEvent_PlayerRespawnEvent',
    BREAK_BLOCK: 'BlockEvent_BreakEvent',
  };
  const eventId = (v) => LEGACY[v] || v;

  function eventOptions(category) {
    return Object.entries(EVENTS)
      .filter(([, e]) => e.category === category)
      .map(([id, e]) => [e.type, id]);
  }

  function install(Blockly) {
    // Accepts any known event id, whatever the category shows, so saved
    // blocks load before or without their category.
    class EventDropdown extends Blockly.FieldDropdown {
      doClassValidation_(v) {
        const id = eventId(v);
        return id in EVENTS ? id : null;
      }
      // Options depend on the category: never use the cached list.
      getOptions() {
        return super.getOptions(false);
      }
    }

    Blockly.Blocks['forge_event_handler'] = {
      init() {
        const eventField = new EventDropdown(() => {
          const cat = this.getFieldValue('CATEGORY') || 'player';
          const opts = eventOptions(cat);
          const cur = this.getFieldValue('EVENT');
          if (cur && EVENTS[cur] && EVENTS[cur].category !== cat) {
            opts.unshift([EVENTS[cur].type, cur]);
          }
          return opts;
        }, (v) => {
          const e = EVENTS[eventId(v)];
          this.setTooltip(e ? e.type + (e.doc ? ': ' + e.doc : '') : '');
          return undefined;
        });
        const catField = new Blockly.FieldDropdown(CATEGORIES);

        this.appendDummyInput()
          .appendField('when')
          .appendField(catField, 'CATEGORY')
          .appendField(eventField, 'EVENT');
        this.appendStatementInput('DO').appendField('do');
        this.setPreviousStatement(true, 'member');
        this.setNextStatement(true, 'member');
        this.setColour(230);
        this.setFieldValue('PlayerEvent_PlayerLoggedInEvent', 'EVENT');
      },
      // Keep the two dropdowns in step: a new category picks its first
      // event; an event (also one loaded from a save) sets its category.
      onchange(e) {
        if (e.blockId !== this.id && !(e.ids || []).includes(this.id)) return;
        const ev = EVENTS[this.getFieldValue('EVENT')];
        const cat = this.getFieldValue('CATEGORY');
        if (!ev || ev.category === cat) return;
        if (e.type === Blockly.Events.BLOCK_CHANGE && e.name === 'CATEGORY') {
          this.setFieldValue(eventOptions(cat)[0][1], 'EVENT');
        } else if (e.type === Blockly.Events.BLOCK_CHANGE ||
          e.type === Blockly.Events.BLOCK_CREATE) {
          this.setFieldValue(ev.category, 'CATEGORY');
        }
      },
    };

    // A class holds members: event handlers and functions. Its imports come
    // from what the members' blocks need.
    const RETURNS = [['nothing (void)', 'void'], ['logic', 'boolean'], ['number', 'double'],
      ['text', 'String'], ['entity', 'Entity'], ['item', 'ItemStack']];
    Blockly.common.defineBlocksWithJsonArray([{
      type: 'forge_class',
      message0: 'class %1 in package %2 %3 %4',
      args0: [
        { type: 'field_input', name: 'CLASS_NAME', text: 'WelcomeHandler' },
        { type: 'field_input', name: 'PACKAGE', text: 'net.susu609.the8dungeon.event' },
        { type: 'input_dummy' },
        { type: 'input_statement', name: 'MEMBERS', check: 'member' },
      ],
      colour: 30,
      tooltip: 'One Java file. Put event handlers and functions inside; imports are added for you.',
    }, {
      type: 'forge_function',
      message0: 'function %1 returns %2 %3 do %4 return %5',
      args0: [
        { type: 'field_input', name: 'NAME', text: 'doSomething' },
        { type: 'field_dropdown', name: 'RET', options: RETURNS },
        { type: 'input_dummy' },
        { type: 'input_statement', name: 'DO' },
        { type: 'input_value', name: 'RETURN' },
      ],
      previousStatement: 'member',
      nextStatement: 'member',
      colour: 290,
      tooltip: 'A private static method. It takes entity/world/x/y/z only if its blocks use them.',
    }, {
      type: 'forge_call',
      message0: 'call %1',
      args0: [{ type: 'field_input', name: 'NAME', text: 'doSomething' }],
      previousStatement: null,
      nextStatement: null,
      colour: 290,
      tooltip: 'Run a function of this class.',
    }, {
      type: 'forge_call_value',
      message0: 'call %1',
      args0: [{ type: 'field_input', name: 'NAME', text: 'doSomething' }],
      output: null,
      colour: 290,
      tooltip: 'The value a function of this class returns.',
    }]);

    Blockly.common.defineBlocksWithJsonArray([{
      type: 'forge_send_message',
      message0: 'send player %1 %2',
      args0: [
        {
          type: 'field_dropdown',
          name: 'MODE',
          options: [
            ['translation key', 'KEY'],
            ['literal text (debug)', 'LITERAL'],
          ],
        },
        { type: 'field_input', name: 'TEXT', text: 'message.susu609.welcome' },
      ],
      previousStatement: null,
      nextStatement: null,
      colour: 160,
      tooltip:
        'player.sendSystemMessage(...). Needs an event with a player. Use ' +
        'a translation key in real code; add it to en_us.json and vi_vn.json.',
    }]);
  }

  // Saves from before the class block: the event block was the class.
  function migrate(state) {
    const top = state?.blocks?.blocks || [];
    state.blocks && (state.blocks.blocks = top.map((b) => {
      if (b.type !== 'forge_event_handler' || !b.fields?.CLASS_NAME) return b;
      const { CLASS_NAME, PACKAGE, ...rest } = b.fields;
      return { type: 'forge_class', x: b.x, y: b.y, id: b.id,
        fields: { CLASS_NAME, PACKAGE: PACKAGE || 'net.susu609.the8dungeon.event' },
        inputs: { MEMBERS: { block: { ...b, x: undefined, y: undefined,
          id: undefined, fields: rest } } } };
    }));
    return state;
  }

  const api = { EVENTS, CATEGORIES, LEGACY, eventId, install, migrate };
  if (typeof module !== 'undefined') module.exports = api;
  else root.ForgeBlocks = api;
})(this);

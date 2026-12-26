/*
 * What an AI can do with the blocks, over the MCP server of the IDEA plugin
 * (tools/blockly-idea). mcp-tools.js describes the tools to it. A block goes in
 * as { type, fields, inputs }; everything is checked on a workspace that is not
 * shown before the user's own changes.
 */
{
  const EVENT_PKG = 'net.susu609.the8dungeon.event';
  const JAVA_TEXT = /^java_(code|code_get|expr|stmt)$/;
  const INPUT = () => Blockly.inputs.inputTypes;
  let page = null; // { ws, java, openClass(path), addDraft(blocks), drafts(), code(), path() }

  class Wrong extends Error {}
  // The names most like a wrong one, by the letter pairs they share.
  const pairs = (w) => new Set(Array.from({ length: Math.max(0, w.length - 1) }, (_, i) => w.slice(i, i + 2).toLowerCase()));
  const near = (word, list) => {
    const want = pairs(String(word));
    const score = (x) => { const p = pairs(x); return 2 * [...want].filter((y) => p.has(y)).length / (want.size + p.size); };
    return [...new Set(list)].map((x) => [x, score(x)]).sort((x, y) => y[1] - x[1]).slice(0, 6).map((x) => x[0]);
  };

  // ---- blocks from outside ----

  const eventOf = (name) => {
    const n = String(name).replace(/[.$]/g, '_');
    if (ForgeBlocks.EVENTS[n]) return n;
    return Object.keys(ForgeBlocks.EVENTS).find((id) => id.endsWith('_' + n)) || null;
  };

  function setField(block, name, value, at, errors) {
    const field = block.getField(name);
    if (!field) {
      const names = [...block.getFields()].map((f) => f.name).filter(Boolean);
      return errors.push(at + ': no field ' + name + '; it has ' + (names.join(', ') || 'none'));
    }
    let v = typeof value === 'boolean' ? String(value).toUpperCase() : String(value);
    if (block.type === 'forge_event_handler' && name === 'EVENT') {
      const id = eventOf(v);
      if (!id) return errors.push(at + ': no event ' + v + '; near: ' + near(v, Object.keys(ForgeBlocks.EVENTS)).join(', '));
      block.setFieldValue(ForgeBlocks.EVENTS[id].category, 'CATEGORY');
      v = id;
    }
    if (field.getOptions) {
      const options = field.getOptions(false).map((o) => o[1]);
      const same = options.find((o) => o === v) || options.find((o) => o.toLowerCase() === v.toLowerCase());
      if (same === undefined) return errors.push(at + ': ' + name + ' cannot be ' + v + '; choices: ' + near(v, options).join(', '));
      v = same;
    }
    const before = field.getValue();
    field.setValue(v);
    // A refused value leaves the old one.
    if (String(field.getValue()) === String(before) && String(before) !== v && Number(before) !== Number(v)) {
      errors.push(at + ': ' + name + ' does not accept ' + v);
    }
  }

  function build(ws, node, at, errors) {
    if (!node || typeof node.type !== 'string') { errors.push(at + ': a block needs a type'); return null; }
    const here = at + ' ' + node.type;
    if (OwnBlocks.waiting(node.type)) { errors.push(here + ': the user has not added this block yet; use java_code for now'); return null; }
    if (!Blockly.Blocks[node.type]) {
      errors.push(here + ': no such block; use search_blocks. Near: ' + near(node.type, FindBlock.all().map((b) => b.json.type)).join(', '));
      return null;
    }
    // Starts as in the toolbox, so that inputs left out have their defaults.
    const start = structuredClone(FindBlock.all().find((b) => b.json.type === node.type)?.json || { type: node.type });
    for (const name of Object.keys(node.inputs || {})) delete start.inputs?.[name];
    delete start.next;
    const block = Blockly.serialization.blocks.append(start, ws);
    // Examples of the toolbox inside a "do" are not defaults.
    for (const i of block.inputList) if (i.type === INPUT().STATEMENT) i.connection.targetBlock()?.dispose();
    for (const [name, value] of Object.entries(node.fields || {})) setField(block, name, value, here, errors);
    for (const [name, kids] of Object.entries(node.inputs || {})) {
      const input = block.getInput(name);
      if (!input?.connection) {
        const names = block.inputList.filter((i) => i.connection).map((i) => i.name);
        errors.push(here + ': no input ' + name + '; it has ' + (names.join(', ') || 'none'));
        continue;
      }
      const list = Array.isArray(kids) ? kids : [kids];
      if (input.type === INPUT().VALUE) {
        if (list.length !== 1) { errors.push(here + ': ' + name + ' takes one value block'); continue; }
        const kid = build(ws, list[0], here + ' › ' + name, errors);
        if (kid) connect(ws, input.connection, kid.outputConnection, here + ' › ' + name, kid, errors);
      } else stack(ws, input.connection, list, here + ' › ' + name, errors);
    }
    return block;
  }

  function connect(ws, spot, plug, at, kid, errors) {
    // Blockly lets a plain statement into a class: it has no check.
    const member = (c) => !!c?.getCheck()?.includes('member');
    if (plug && member(spot) === member(plug) && ws.connectionChecker.canConnect(spot, plug, false)) { spot.connect(plug); return true; }
    const accepts = spot.getCheck()?.join(' or ');
    errors.push(at + ': ' + kid.type + ' does not fit here' +
      (plug ? (accepts ? ', it accepts ' + accepts : '') + (plug.getCheck() ? ' and the block is ' + plug.getCheck().join(' or ') : '')
        : kid.outputConnection ? ': it is a value, not a statement' : ': it is a statement, not a value'));
    return false;
  }

  function stack(ws, spot, list, at, errors) {
    let next = spot;
    list.forEach((node, i) => {
      const kid = build(ws, node, at + '[' + i + ']', errors);
      if (kid && next && connect(ws, next, kid.previousConnection, at + '[' + i + ']', kid, errors)) next = kid.nextConnection;
    });
  }

  // Runs make(ws, errors) unseen; throws what is wrong.
  function trial(make) {
    const ws = new Blockly.Workspace();
    Blockly.Events.disable();
    try {
      const errors = [];
      const out = make(ws, errors);
      if (errors.length) throw new Wrong('Nothing was changed.\n' + errors.map((e) => '- ' + e.trim()).join('\n'));
      return out;
    } finally {
      ws.dispose();
      Blockly.Events.enable();
    }
  }

  const save = (block) => Blockly.serialization.blocks.save(block, { saveIds: false });

  // Java written as text: what the blocks could not say.
  function javaText(nodes, out = []) {
    for (const n of nodes) {
      if (!n) continue;
      if (JAVA_TEXT.test(n.type)) out.push(n.fields?.CODE || '');
      for (const k of Object.values(n.inputs || {})) javaText(Array.isArray(k) ? k : [k], out);
    }
    return out;
  }

  // What the generator says in comments when a block cannot work where it is.
  const remarks = (code) => (code.match(/\/\/.*|\/\*[\s\S]*?\*\//g) || []).map((c) => c.trim());

  // Sockets that need a block; those that allow "Null" may stay empty.
  const empty = () => page.ws.getAllBlocks(true).filter((b) => !/^java_/.test(b.type)).flatMap((b) => b.inputList
    .filter((i) => i.type === INPUT().VALUE && i.connection.getCheck() && !i.connection.getCheck().includes('Null') && !i.connection.targetBlock())
    .map((i) => b.type + ' › ' + i.name));

  async function report(nodes, note, before = '') {
    const code = page.code();
    const old = new Set(remarks(before));
    const raw = javaText(nodes);
    const notes = remarks(code).filter((c) => !old.has(c) && !raw.some((r) => r.includes(c)));
    const problems = (await Problems.of(page.path() || '(new)', code)).filter((p) => p.level !== 'weak');
    const holes = empty();
    return { done: note, java: code,
      problems: problems.map((p) => p.level + ', line ' + p.line + ': ' + p.text),
      ...(holes.length ? { emptyInputs: holes } : {}),
      ...(notes.length ? { cannotWorkHere: notes } : {}),
      ...(raw.length ? { javaText: raw, hint: 'These parts are Java text, not blocks. If one is worth using again, propose it with suggest_block.' } : {}) };
  }

  // ---- the tools ----

  const kindOf = (block) => (block.outputConnection
    ? 'value' + (block.outputConnection.getCheck() ? ' ' + block.outputConnection.getCheck().join(' or ') : '')
    : block.previousConnection?.getCheck()?.includes('member') ? 'member of a class'
      : block.previousConnection ? 'statement' : 'class');

  function find(name) {
    const file = String(name).replace(/\.java$/, '').split(/[./]/).pop();
    const path = RepoLink.classPath(file);
    return { file, path, draft: page.drafts().find((d) => d.name === file) };
  }

  const TOOLS = {
    search_blocks({ query = '', group = '', limit = 25 }) {
      const all = FindBlock.all();
      const inGroup = (b) => b.where.toLowerCase().includes(group.toLowerCase());
      const want = query.toLowerCase().split(/\s+/).filter(Boolean);
      if (!want.length && !group) {
        const count = {};
        for (const b of all) count[b.where] = (count[b.where] || 0) + 1;
        return { groups: count };
      }
      const own = (b) => want.every((w) => b.text.toLowerCase().includes(w));
      const found = all.filter((b) => inGroup(b) && want.every((w) => b.words.includes(w))).sort((a, b) => own(b) - own(a));
      return { found: found.length,
        blocks: found.slice(0, Math.max(1, Math.min(limit, 100))).map((b) => ({ type: b.json.type,
          ...(b.json.type === 'forge_event_handler' ? { fields: { EVENT: b.json.fields.EVENT } } : {}), text: b.text, group: b.where })),
        ...(found.length ? {} : { hint: 'Try one other word. If nothing fits, use java_code and propose a block with suggest_block.' }) };
    },

    describe_blocks({ types }) {
      if (!Array.isArray(types)) throw new Wrong('types must be a list');
      const ws = new Blockly.Workspace();
      Blockly.Events.disable();
      try {
        return { blocks: types.slice(0, 20).map((type) => {
          if (!Blockly.Blocks[type]) return { type, error: 'no such block; use search_blocks' };
          const json = structuredClone(FindBlock.all().find((b) => b.json.type === type)?.json || { type });
          delete json.next;
          const block = Blockly.serialization.blocks.append(json, ws);
          const fields = {};
          for (const f of block.getFields()) {
            if (!f.name || !f.EDITABLE) continue;
            const options = f.getOptions?.(false).map((o) => (o[0] === o[1] ? o[1] : o[1] + ' (' + o[0] + ')'));
            fields[f.name] = { default: f.getValue(), ...(type === 'forge_event_handler' && f.name === 'EVENT'
              ? { note: 'Any of the ' + Object.keys(ForgeBlocks.EVENTS).length + ' events: find it with search_blocks' }
              : options ? { choices: options.slice(0, 60), ...(options.length > 60 ? { more: options.length - 60 } : {}) } : {}) };
          }
          const inputs = {};
          for (const i of block.inputList) {
            if (!i.connection) continue;
            inputs[i.name] = i.type === INPUT().VALUE ? 'value ' + (i.connection.getCheck()?.join(' or ') || 'of any kind') : 'blocks';
          }
          const tip = Blockly.Tooltip.getTooltipOfObject(block);
          return { type, text: block.toString(), is: kindOf(block), fields, inputs, ...(tip ? { tip } : {}) };
        }) };
      } finally { ws.dispose(); Blockly.Events.enable(); }
    },

    async read_class({ name }) {
      if (!name) return { classes: RepoLink.index.javaFiles.map((p) => p.replace(/^src\/main\/java\//, '')), drafts: page.drafts().map((d) => d.name) };
      const { file, path, draft } = find(name);
      if (!path && !draft) throw new Wrong('No class ' + file + '. Near: ' + near(file, RepoLink.index.javaFiles.map((p) => p.split('/').pop().slice(0, -5))).join(', '));
      const java = path ? await page.textOf(path) : draft.code();
      const problems = await Problems.of(path || '(new)', java);
      const members = [...java.matchAll(/^ {4}(?! )(?:[\w@<>\[\], .?]+ )?(\w+)\s*\(/gm)].map((m) => m[1]).filter((m) => !/^(if|for|while|switch)$/.test(m));
      return { path: path || 'draft', functions: [...new Set(members)], java,
        problems: problems.filter((p) => p.level !== 'weak').map((p) => p.level + ', line ' + p.line + ': ' + p.text) };
    },

    async make_class({ name, package: pkg = EVENT_PKG, members }) {
      if (!Array.isArray(members) || !members.length) throw new Wrong('members must be a list of blocks');
      const { path, draft } = find(name);
      if (path || draft) throw new Wrong(name + ' exists already; use add_blocks, or another name');
      const node = { type: 'forge_class', fields: { CLASS_NAME: name, PACKAGE: pkg }, inputs: { MEMBERS: members } };
      const json = trial((ws, errors) => { const b = build(ws, node, '', errors); return errors.length ? null : save(b); });
      page.addDraft({ blocks: { languageVersion: 0, blocks: [{ ...json, x: 30, y: 30 }] } });
      return report(members, name + ' is shown to the user as a draft. They press Save to write it into the project.');
    },

    async add_blocks({ class: name, function: fn, at = 'end', blocks }) {
      if (!Array.isArray(blocks) || !blocks.length) throw new Wrong('blocks must be a list');
      const { file, path, draft } = find(name);
      if (!path && !draft) throw new Wrong('No class ' + file + '; use make_class');
      const list = trial((ws, errors) => {
        const made = blocks.map((n, i) => build(ws, n, 'blocks[' + i + ']', errors));
        made.forEach((b, i) => {
          if (b && !b.previousConnection) errors.push('blocks[' + i + ']: ' + b.type + ' is a value, not a statement');
          else if (b && !fn !== !!b.previousConnection.getCheck()?.includes('member')) {
            errors.push('blocks[' + i + ']: ' + b.type + (fn ? ' is a member of a class: leave "function" out' : ' is a statement: name the "function" it goes into'));
          }
        });
        return errors.length ? null : made.map(save);
      });
      if (draft) page.openDraft(draft); else await page.openClass(path);
      const { ws } = page;
      const before = page.code();
      const cls = ws.getAllBlocks(false).find((b) => /^(java|forge)_class$/.test(b.type));
      if (!cls) throw new Wrong(file + ' has no class block');
      let spot;
      if (fn) {
        const holder = ws.getAllBlocks(false).find((b) => /^(java_member|forge_function|forge_event_handler)$/.test(b.type) && nameOf(b) === fn);
        if (!holder) {
          throw new Wrong('No function ' + fn + ' in ' + file + '; it has ' + (ws.getAllBlocks(false).map(nameOf).filter(Boolean).join(', ') || 'none'));
        }
        spot = holder.inputList.find((i) => i.type === INPUT().STATEMENT && i.name !== 'ANN')?.connection;
      } else spot = cls.inputList.filter((i) => i.type === INPUT().STATEMENT && i.name !== 'ANN').at(-1)?.connection;
      if (!spot) throw new Wrong('There is no place for blocks in ' + (fn || file));
      let after = spot;
      if (at !== 'start') while (after.targetBlock()) after = after.targetBlock().nextConnection || (() => { throw new Wrong('Nothing can follow the last block of ' + (fn || file) + '; use at: "start"'); })();
      const group = Blockly.Events.getGroup();
      Blockly.Events.setGroup(true);
      try {
        const rest = after.targetConnection;
        const made = [];
        for (const json of list) {
          const b = Blockly.serialization.blocks.append(json, ws, { recordUndo: true });
          made.push(b);
          if (!ws.connectionChecker.canConnect(after, b.previousConnection, false)) {
            made.forEach((x) => x.dispose());
            if (rest && !rest.isConnected()) after.connect(rest);
            throw new Wrong('Nothing was changed. ' + b.type + ' does not fit in ' + (fn || 'the class') +
              (fn ? '; it is a member, leave "function" out' : '; statements need "function"'));
          }
          after.connect(b.previousConnection);
          after = b.nextConnection;
        }
        if (rest && !rest.isConnected()) after?.connect(rest);
        Blockly.common.setSelected(made[0]);
        ws.centerOnBlock(made[0].id);
      } finally { Blockly.Events.setGroup(group); }
      await new Promise((done) => setTimeout(done, 400)); // written into the editor
      return report(blocks, draft ? 'Added to the draft ' + file : 'Added to ' + file + '; Ctrl+Z takes it back', before);
    },

    suggest_block(block) {
      const wrong = OwnBlocks.propose(block);
      if (wrong.length) throw new Wrong('Not proposed.\n' + wrong.map((w) => '- ' + w).join('\n'));
      return { done: 'The user sees it under "New blocks" and adds or discards it. Until then use java_code in its place.' };
    },
  };

  function nameOf(b) {
    if (b.type === 'forge_event_handler') return 'on' + ForgeBlocks.EVENTS[b.getFieldValue('EVENT')].type.split('.').pop().replace(/Event$/, '');
    return /^(java_member|forge_function)$/.test(b.type) ? b.getFieldValue('NAME') : null;
  }

  window.Mcp = {
    init(hooks) { page = hooks; },
    // -> { text, error }
    async run(name, args) {
      try {
        if (!TOOLS[name]) throw new Wrong('No tool ' + name);
        return { text: JSON.stringify(await TOOLS[name](args || {}), null, 1), error: false };
      } catch (e) {
        return { text: e instanceof Wrong ? e.message : 'The page failed: ' + e.message, error: true };
      }
    },
  };
}

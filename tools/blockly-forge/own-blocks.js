/*
 * Blocks of the project itself: an AI proposes them through MCP (mcp.js), the
 * user adds or discards them here. They work like the MCreator blocks of
 * mc-blocks.js, with only the simplest placeholders. IntelliJ keeps them in
 * tools/blockly-forge/my-blocks.json; the browser has a copy, so that drafts
 * made of them open before that file is read.
 *
 * One block: { type, text, args, kind, gives, colour, code, imports, tip, why, added }
 */
{
  const STORE = 'the8dungeon-blockly-own';
  const GROUP = 'My blocks';
  const $ = (id) => document.getElementById(id);
  const ARGS = { text: 'field_input', number: 'field_number', choice: 'field_dropdown',
    value: 'input_value', blocks: 'input_statement' };
  // ${input$x}, ${field$x}, ${statement$x}, or one of these around inputs.
  const PLACE = /\$\{((?:[^{}"]|"[^"]*")*)\}/g;
  const NAME = '(?:input|field)\\$\\w+';
  const ALLOWED = new RegExp('^(?:' + NAME + '|statement\\$\\w+|(?:opt\\.to(?:Int|Float|Double)|toBlockPos|toResourceLocation|' +
    'mappedBlockToBlock|mappedBlockToBlockStateCode|mappedMCItemToItem|mappedMCItemToItemStackCode)\\(' + NAME +
    '(?:, ?(?:' + NAME + '|\\d+))*\\))$');
  let list = [];
  let page = null; // { toolbox, changed(), save(text) }

  const group = { kind: 'category', name: GROUP, categorystyle: 'advanced', contents: [] };

  function defOf(b) {
    return { type: b.type, message0: b.text, colour: b.colour ?? 250, tooltip: b.tip || '',
      args0: b.args.map((a) => ({ type: ARGS[a.is], name: a.name,
        ...(a.is === 'choice' ? { options: a.options.map((o) => (Array.isArray(o) ? o : [o, o])) } : {}),
        ...(a.is === 'text' ? { text: a.default ?? '' } : {}),
        ...(a.is === 'number' ? { value: a.default ?? 0 } : {}),
        ...(a.is === 'value' && a.accepts ? { check: a.accepts } : {}) })),
      inputsInline: !b.args.some((a) => a.is === 'blocks'),
      ...(b.kind === 'value' ? { output: b.gives || null } : { previousStatement: null, nextStatement: null }) };
  }

  // What is wrong with a proposal, as text for who made it.
  function faults(b, taken) {
    const out = [];
    if (!/^my_[a-z0-9_]+$/.test(b.type || '')) out.push('type must look like my_launch_player');
    else if (taken(b.type)) out.push('type ' + b.type + ' exists already');
    if (!/^(statement|value)$/.test(b.kind || '')) out.push('kind must be statement or value');
    if (typeof b.text !== 'string' || !b.text.trim()) out.push('text is missing');
    if (typeof b.code !== 'string' || !b.code.trim()) return [...out, 'code is missing'];
    if (!Array.isArray(b.args)) return [...out, 'args must be a list'];
    const names = new Map();
    for (const a of b.args) {
      if (!/^\w+$/.test(a.name || '') || names.has(a.name)) out.push('each arg needs its own name of letters and digits');
      if (!ARGS[a.is]) out.push('arg ' + a.name + ': "is" must be one of ' + Object.keys(ARGS).join(', '));
      if (a.is === 'choice' && !a.options?.length) out.push('arg ' + a.name + ': options are missing');
      if (b.kind === 'value' && a.is === 'blocks') out.push('a value block cannot hold blocks');
      names.set(a.name, a.is);
    }
    const shown = [...String(b.text).matchAll(/%(\d+)/g)].map((m) => +m[1]).sort((x, y) => x - y);
    if (shown.join() !== b.args.map((_, i) => i + 1).join()) {
      out.push('text must hold ' + (b.args.map((_, i) => '%' + (i + 1)).join(' ') || 'no %1') + ' once each, for the args in order');
    }
    if (/<[#@]/.test(b.code)) out.push('code: FreeMarker directives are not allowed');
    const used = new Set();
    for (const [, e] of b.code.matchAll(PLACE)) {
      if (!ALLOWED.test(e.trim())) out.push('code: ${' + e + '} is not allowed; see the tool description');
      for (const [, sort, n] of e.matchAll(/(input|field|statement)\$(\w+)/g)) {
        used.add(n);
        const want = { input: ['value'], field: ['text', 'number', 'choice'], statement: ['blocks'] }[sort];
        if (!names.has(n)) out.push('code: there is no arg ' + n);
        else if (!want.includes(names.get(n))) out.push('code: arg ' + n + ' is a ' + names.get(n) + ', so ' + sort + '$ does not fit');
      }
    }
    for (const n of names.keys()) if (!used.has(n)) out.push('code does not use arg ' + n);
    if ((b.imports || []).some((i) => !/^[a-z]\w*(\.\w+)+$/.test(i))) out.push('imports must be full class names');
    return [...new Set(out)];
  }

  function define(b) {
    if (Blockly.Blocks[b.type]) return;
    for (const full of b.imports || []) {
      const name = full.split('.').pop();
      if (!McBlocks.IMPORTS[name]) McBlocks.IMPORTS[name] = full;
    }
    McBlocks.add({ type: b.type, def: defOf(b), toolbox: 'own', init: '', code: b.code, status: 'ok' });
  }

  const drop = (b) => {
    delete Blockly.Blocks[b.type];
    delete page?.java.forBlock[b.type];
  };

  function keep() {
    const text = JSON.stringify(list, null, 1) + '\n';
    try { localStorage.setItem(STORE, text); } catch (e) {}
    page?.save?.(text);
  }

  function refresh() {
    group.contents = list.filter((b) => b.added).map((b) => ({ kind: 'block', type: b.type }));
    const at = page.toolbox.indexOf(group);
    if (group.contents.length && at < 0) page.toolbox.unshift(group);
    if (!group.contents.length && at >= 0) page.toolbox.splice(at, 1);
    const waiting = list.filter((b) => !b.added).length;
    $('ownb').hidden = !waiting;
    $('ownb').textContent = 'New blocks (' + waiting + ')';
    page.changed?.();
  }

  function take(text) {
    let read;
    try { read = JSON.parse(text); } catch (e) { return; }
    for (const b of Array.isArray(read) ? read : []) {
      // Once defined, the file no longer changes a block until the next start.
      if (list.some((x) => x.type === b.type) || faults(b, (t) => !!Blockly.Blocks[t]).length) continue;
      define(b);
      list.push(b);
    }
  }

  // ---- the user decides ----

  function draw() {
    const waiting = list.filter((b) => !b.added);
    if (!waiting.length) return $('own').close();
    $('ownlist').replaceChildren(...waiting.map((b) => {
      const li = document.createElement('li');
      const add = (tag, text, cls = '') => {
        const el = Object.assign(document.createElement(tag), { textContent: text, className: cls });
        li.append(el);
        return el;
      };
      let n = 0;
      add('b', b.text.replace(/%\d+/g, () => '[' + b.args[n++].name + ']'));
      if (b.why) add('p', b.why);
      add('code', b.code);
      const yes = add('button', 'Add to toolbox');
      yes.onclick = () => { b.added = true; keep(); refresh(); draw(); };
      const no = add('button', 'Discard', 'ghost');
      no.onclick = () => { list = list.filter((x) => x !== b); drop(b); keep(); refresh(); draw(); };
      return li;
    }));
  }

  window.OwnBlocks = {
    install(java, toolbox) {
      page = { java, toolbox };
      try { take(localStorage.getItem(STORE) || '[]'); } catch (e) {}
      refresh();
      $('ownb').onclick = () => { draw(); $('own').showModal(); };
      $('ownclose').onclick = () => $('own').close();
    },
    // changed: the toolbox is to be drawn again.
    onChange(run) { page.changed = run; },
    // The file of the project, and how to write it.
    link(text, save) {
      if (text) take(text);
      page.save = save;
      refresh();
    },
    // -> what is wrong, or nothing: then it waits for the user.
    propose(b) {
      const wrong = faults(b, (t) => !!Blockly.Blocks[t]);
      if (wrong.length) return wrong;
      const own = Object.fromEntries(['type', 'text', 'args', 'kind', 'gives', 'colour', 'code', 'imports', 'tip', 'why']
        .filter((k) => b[k] !== undefined).map((k) => [k, b[k]]));
      try {
        define(own);
        // An unknown place in the code only shows when it is written out.
        const ws = new Blockly.Workspace();
        try { ForgeJava.generateFiles(java(), ws, false); ws.newBlock(own.type); } finally { ws.dispose(); }
      } catch (e) { drop(own); return [e.message]; }
      list.push({ ...own, added: false });
      keep();
      refresh();
      return [];
    },
    waiting: (type) => list.some((b) => b.type === type && !b.added),
    all: () => list,
  };
  const java = () => page.java;
}

/*
 * Workspace page: several classes, each one saved Blockly workspace; the
 * open ones are tabs, all of them are tiles in the Workspace tab. The whole set lives in localStorage and can be exported
 * or imported as JSON.
 */
{
  const STORE = 'the8dungeon-blockly-workspace';
  const OLD_STORE = 'the8dungeon-blockly'; // single-file page, step 1
  const $ = (id) => document.getElementById(id);

  ForgeBlocks.install(Blockly);
  const java = ForgeJava.create(Blockly, ForgeBlocks.EVENTS);
  McBlocks.install(Blockly, java);
  CoreBlocks.install(Blockly, java);
  CommandBlocks.install(Blockly, java, ForgeBlocks.EVENTS);
  JavaBlocks.install(Blockly, java);

  // Toolbox in the same order, names and hues as MCreator's procedure
  // editor (plugins/mcreator-core: toolbox_procedure.xml and the
  // procedures/$*.json categories). Empty groups say so.
  const soon = [{ kind: 'label', text: 'No blocks yet' }];
  const cat = (name, style, contents) =>
    ({ kind: 'category', name, categorystyle: style,
      contents: contents && contents.length ? contents : soon });
  // MCreator blocks that compile for Forge 1.20.1, by MCreator toolbox id.
  const mc = (id, extra) => (extra || []).concat(McBlocks.toolboxBlocks(id));
  const b = (type) => ({ kind: 'block', type });
  const TOOLBOX_COLOURS = [
    ['java', '290'],
    ['events', '230'], ['block', '60'], ['commands', '280'],
    ['damage', '320'], ['direction', '20'], ['entity', '195'],
    ['item', '350'], ['player', '175'], ['projectile', '300'],
    ['gui', '110'], ['world', '35'], ['mccomp', '360'], ['vars', '150'],
    ['flow', '120'], ['logic', '210'], ['math', '230'], ['vector', '270'],
    ['text', '160'], ['time', '#628c94'], ['advanced', '250'],
  ];
  const TOOLBOX = [
    cat('Global triggers', 'events', [
      { kind: 'label', text: 'A class holds events and functions' },
      { kind: 'block', type: 'forge_class' },
      { kind: 'block', type: 'forge_event_handler' },
      { kind: 'label', text: 'Functions' },
      { kind: 'block', type: 'forge_function' },
      { kind: 'block', type: 'forge_call' },
      { kind: 'block', type: 'forge_call_value' },
    ]),
    cat('Java code', 'java', [
      { kind: 'label', text: 'For classes opened from the repo' }, ...JavaBlocks.TOOLBOX,
      { kind: 'label', text: 'Annotations: drop above a function, field or class name' },
      ...JavaBlocks.ANNOTATIONS]),
    { kind: 'sep' },
    { kind: 'category', name: 'Block procedures', categorystyle: 'block',
      contents: [cat('Actions', 'block', mc('blockactions')),
        cat('Data', 'block', mc('blockdata')),
        cat('Energy & fluid', 'block', mc('energyandfluid'))] },
    cat('Command parameters', 'commands', CommandBlocks.TOOLBOX),
    cat('Damage procedures', 'damage', mc('damagesources')),
    cat('Direction procedures', 'direction', mc('directionactions')),
    { kind: 'category', name: 'Entity procedures', categorystyle: 'entity',
      contents: [cat('Actions', 'entity', mc('entitymanagement')),
        cat('Data', 'entity', mc('entitydata'))] },
    { kind: 'category', name: 'Item procedures', categorystyle: 'item',
      contents: [cat('Actions', 'item', mc('itemmanagement')),
        cat('Data', 'item', mc('itemdata'))] },
    { kind: 'category', name: 'Player procedures', categorystyle: 'player',
      contents: [
        cat('Actions', 'player',
          mc('playermanagement', [b('forge_send_message')])),
        cat('Data', 'player', mc('playerdata')),
      ] },
    cat('Projectile procedures', 'projectile', mc('projectilemanagement')),
    cat('Slot & GUI procedures', 'gui', mc('guimanagement')),
    { kind: 'category', name: 'World procedures', categorystyle: 'world',
      contents: [cat('Actions', 'world', mc('worldmanagement')),
        cat('Data', 'world', mc('worlddata')),
        cat('Scoreboard', 'world', mc('scoreboard'))] },
    { kind: 'sep' },
    cat('Minecraft components', 'mccomp', mc('mcelements', CoreBlocks.TOOLBOX.components)),
    { kind: 'sep' },
    cat('Variables', 'vars', CoreBlocks.TOOLBOX.vars),
    { kind: 'sep' },
    cat('Flow control', 'flow', mc('logicloops', CoreBlocks.TOOLBOX.flow)),
    cat('Logic', 'logic', mc('logicoperations', CoreBlocks.TOOLBOX.logic)),
    cat('Math', 'math', mc('math', CoreBlocks.TOOLBOX.math)),
    cat('Vectors', 'vector', mc('vector')),
    cat('Text', 'text', mc('text', CoreBlocks.TOOLBOX.text)),
    cat('Date and time', 'time', CoreBlocks.TOOLBOX.time),
    { kind: 'sep' },
    cat('Advanced', 'advanced', mc('advanced', CoreBlocks.TOOLBOX.advanced)),
  ];

  OwnBlocks.install(java, TOOLBOX);

  // IntelliJ Darcula look for the block area.
  const darcula = Blockly.Theme.defineTheme('darcula', {
    base: Blockly.Themes.Classic,
    componentStyles: {
      workspaceBackgroundColour: '#2b2b2b',
      toolboxBackgroundColour: '#313335',
      toolboxForegroundColour: '#bbbbbb',
      flyoutBackgroundColour: '#3c3f41',
      flyoutForegroundColour: '#bbbbbb',
      flyoutOpacity: 1,
      scrollbarColour: '#5a5d5f',
      scrollbarOpacity: 0.8,
      insertionMarkerColour: '#ffffff',
      cursorColour: '#d0d0d0',
    },
    categoryStyles: Object.fromEntries(TOOLBOX_COLOURS.map(([k, c]) =>
      [k, { colour: c[0] === '#' ? c : Blockly.utils.colour.hueToHex(+c) }])),
  });

  // Same query as the phone styles in index.html.
  const PHONE = matchMedia('(max-width:760px),(max-height:500px) and (pointer:coarse)');

  // On touch devices Blockly edits text fields through prompt(), which the
  // artifact frame blocks. Ask in the page instead.
  Blockly.dialog.setPrompt((message, value, done) => {
    const d = $('prompt');
    $('ptitle').textContent = message;
    $('ptext').value = value;
    d.returnValue = 'cancel'; // Esc and the back button keep the old text
    d.onclose = () => done(d.returnValue === 'ok' ? $('ptext').value : null);
    d.showModal();
    $('ptext').select();
  });

  const ws = Blockly.inject('blocks', {
    theme: darcula,
    grid: { spacing: 24, length: 2, colour: '#3a3a3a', snap: false },
    toolbox: { kind: 'categoryToolbox', contents: TOOLBOX },
    trashcan: true,
    plugins: { connectionChecker: JavaBlocks.checker(Blockly) },
    zoom: { controls: false, wheel: true, startScale: PHONE.matches ? 0.7 : 0.9 },
  });

  // Dropdown menus may use the whole page, not only the block area.
  Blockly.DropDownDiv.setBoundsElement(document.body);

  // Before the page's own listener, so a drop is printed already settled.
  JavaBlocks.watch(Blockly, ws);
  OwnBlocks.onChange(() => {
    ws.updateToolbox({ kind: 'categoryToolbox', contents: TOOLBOX });
    FindBlock.forget();
  });
  FindBlock.init(ws, TOOLBOX, () => { if (PHONE.matches) setPicking(true); });

  // ---- state ----

  const uid = () => Math.random().toString(36).slice(2, 10);

  function sheet(className) {
    return { blocks: { blocks: [{
      type: 'forge_class', x: 30, y: 30,
      fields: { CLASS_NAME: className },
      inputs: { MEMBERS: { block: { type: 'forge_event_handler',
        inputs: { DO: { block: { type: 'forge_send_message' } } } } } },
    }] } };
  }

  function nameOf(file) {
    const top = file.blocks?.blocks?.blocks || [];
    const view = top.find((b) => b.type === 'java_class');
    if (view) return JavaBlocks.nameIn(view.fields?.HEAD);
    const cls = top.find((b) => b.type === 'forge_class');
    if (!cls) return 'Untitled';
    return cls.fields?.CLASS_NAME || 'WelcomeHandler';
  }

  function load() {
    try {
      const s = JSON.parse(localStorage.getItem(STORE));
      if (s?.files) {
        s.files.forEach((f) => JavaBlocks.migrate(ForgeBlocks.migrate(f.blocks)));
        return s;
      }
      const old = JSON.parse(localStorage.getItem(OLD_STORE));
      if (old) {
        const f = { id: uid(), blocks: ForgeBlocks.migrate(old) };
        return { version: 1, current: f.id, files: [f] };
      }
    } catch (e) {}
    const f = { id: uid(), blocks: sheet('WelcomeHandler') };
    return { version: 1, current: f.id, files: [f] };
  }

  const state = load();
  // The class in the editor; none when every tab is closed.
  const current = () => state.files.find((f) => f.id === state.current);

  // Repo classes without changes are not saved: they can be opened again.
  let full = false; // browser storage refused the last save
  function persist() {
    const keep = state.files.filter((f) => !f.repo || f.changed || f.kept);
    const at = keep.some((f) => f.id === state.current) ? state.current : null;
    try {
      localStorage.setItem(STORE, JSON.stringify({ ...state, current: at, files: keep }));
      full = false;
    } catch (e) { full = true; }
  }

  function freeName(base) {
    const used = new Set(state.files.map(nameOf));
    let n = 2;
    while (used.has(base + n)) n++;
    return used.has(base) ? base + n : base;
  }

  // ---- Java colouring (IntelliJ Darcula) ----

  const esc = (t) => t.replace(/&/g, '&amp;').replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');

  // Text -> spans; classes[from + i] is the class of character i.
  function paint(text, classes, from) {
    let out = '';
    for (let i = 0; i < text.length;) {
      const cls = classes[from + i];
      let end = i + 1;
      const same = (c) => c === cls || (c?.p && c.p === cls?.p && c.cls === cls.cls);
      while (end < text.length && same(classes[from + end])) end++;
      const t = esc(text.slice(i, end));
      if (cls?.p) {
        out += '<span class="' + (cls.cls || '') + ' p-' + cls.p.level + '" data-p="' + cls.p.a + '" title="' +
          esc(cls.p.text).replace(/"/g, '&quot;') + '">' + t + '</span>';
      } else out += cls ? '<span class="' + cls + '">' + t + '</span>' : t;
      i = end;
    }
    return out;
  }

  // Text with block markers -> coloured HTML; each block's text sits in
  // <span class="blk" data-b="id"> so hovering the block can light it up.
  // Its own words sit in <span class="own">, so that the blocks inside it
  // stay unlit; line indents are left out.
  let shownCode = '';
  let marked = '[]'; // the problems underlined in it
  function setCode(text) {
    shownCode = text;
    let html = '';
    const parts = text.split(
      /(\u0001[^\u0002]*\u0002|\u0003|\u0004[^\u0005]*\u0005|\u0006)/);
    // Coloured as one text: a block's piece alone has no context.
    const classes = JavaColours.classes(
      parts.filter((p) => !/^[\u0001-\u0006]/.test(p)).join(''));
    const marks = Problems.marks(JavaBlocks.plain(text));
    marked = JSON.stringify(marks.map((p) => [p.a, p.b, p.level, p.text]));
    // Errors last, over what else is there.
    for (const p of [...marks].reverse()) {
      for (let i = p.a; i < p.b; i++) classes[i] = { cls: classes[i]?.cls ?? classes[i], p };
    }
    let at = 0;
    for (const part of parts) {
      if (part[0] === '\u0001') {
        html += '<span class="blk" data-b="' + esc(part.slice(1, -1)) + '">';
      } else if (part[0] === '\u0004') {
        const name = part.slice(1, -1).split(':').pop();
        html += '<span class="fld" style="--fc:' +
          (FIELD_COLOURS[name] || '#888') + '">';
      } else if (part === '\u0003' || part === '\u0006') {
        html += '</span>';
      } else {
        for (const s of part.split(/(\s*\n\s*|^\s+|\s+$)/)) {
          html += s.trim() ? '<span class="own">' + paint(s, classes, at) +
            '</span>' : s;
          at += s.length;
        }
      }
    }
    $('code').innerHTML = html;
    lightUp(hovered);
    paintFields();
  }

  // ---- field colours: same colour on the block field and in the code ----

  const FIELD_COLOURS = {
    CLASS_NAME: '#e8bf6a',
    PACKAGE: '#9876aa',
    CATEGORY: '#6897bb',
    EVENT: '#6897bb',
    MODE: '#cc7832',
    TEXT: '#8fb573',
    HEAD: '#e8bf6a',
    NAME: '#e8bf6a',
    PARAMS: '#6897bb',
    LEFT: '#9876aa',
    ANN: '#bbb529',
    DOC: '#7d8c7d',
  };
  const FIELDS = 'the8dungeon-blockly-fields';
  let fieldsOn = true;
  try { fieldsOn = localStorage.getItem(FIELDS) !== 'off'; } catch (e) {}

  function paintFields() {
    for (const block of ws.getAllBlocks(false)) {
      for (const input of block.inputList) {
        for (const field of input.fieldRow) {
          const root = field.getSvgRoot?.();
          const c = FIELD_COLOURS[field.name];
          if (!root || !c) continue;
          const rect = root.querySelector('rect');
          const label = root.querySelector('text');
          if (rect) {
            rect.style.fill = fieldsOn ? c : '';
            rect.style.fillOpacity = fieldsOn ? '1' : '';
          }
          if (label) label.style.fill = fieldsOn ? '#1e1f22' : '';
        }
      }
    }
    $('code').classList.toggle('fields', fieldsOn);
  }
  function showFields() {
    $('fields').textContent = 'Field colours: ' + (fieldsOn ? 'on' : 'off');
    $('fields').setAttribute('aria-pressed', fieldsOn);
  }
  $('fields').onclick = () => {
    fieldsOn = !fieldsOn;
    try { localStorage.setItem(FIELDS, fieldsOn ? 'on' : 'off'); } catch (e) {}
    showFields();
    paintFields();
  };
  showFields();

  // ---- hover a block -> colour its code ----

  const HOVER = 'the8dungeon-blockly-hover';
  let hoverOn = true;
  try { hoverOn = localStorage.getItem(HOVER) !== 'off'; } catch (e) {}
  let hovered = null;

  function lightUp(id) {
    for (const el of $('code').querySelectorAll('.blk.on')) {
      el.classList.remove('on');
      el.style.removeProperty('--hc');
    }
    if (!hoverOn || !id) return;
    const block = ws.getBlockById(id);
    const el = [...$('code').querySelectorAll('.blk')]
      .find((e) => e.dataset.b === id);
    if (!block || !el) return;
    el.style.setProperty('--hc', block.getColour());
    el.classList.add('on');
  }

  function blockIdAt(target) {
    const g = target.closest?.('.blocklyDraggable[data-id]');
    return g ? g.dataset.id : null;
  }
  ws.getParentSvg().addEventListener('mouseover', (e) => {
    hovered = blockIdAt(e.target);
    lightUp(hovered);
  });
  ws.getParentSvg().addEventListener('mouseleave', () => {
    hovered = null;
    lightUp(null);
  });
  // Click (select) a block -> scroll the code panel to its text.
  ws.addChangeListener((e) => {
    if (e.type !== Blockly.Events.SELECTED || !e.newElementId) return;
    lastSelected = e.newElementId;
    showInCode(lastSelected);
  });
  let lastSelected = null;
  function showInCode(id) {
    const el = [...$('code').querySelectorAll('.blk')]
      .find((x) => x.dataset.b === id);
    if (!el) return;
    el.scrollIntoView({ block: 'center', inline: 'nearest', behavior: 'smooth' });
    el.classList.remove('flash');
    void el.offsetWidth;
    el.classList.add('flash');
  }
  function showHover() {
    $('hover').textContent = 'Hover colour: ' + (hoverOn ? 'on' : 'off');
    $('hover').setAttribute('aria-pressed', hoverOn);
  }
  $('hover').onclick = () => {
    hoverOn = !hoverOn;
    try { localStorage.setItem(HOVER, hoverOn ? 'on' : 'off'); } catch (e) {}
    showHover();
    lightUp(hovered);
  };
  showHover();

  // ---- views ----

  let loading = false;

  function open(id) {
    state.current = id;
    const f = current();
    if (f) f.closed = false;
    loading = true;
    ws.clear();
    if (f) {
      Blockly.serialization.workspaces.load(
        ForgeBlocks.migrate(f.blocks), ws, { recordUndo: false });
    }
    ws.clearUndo();
    loading = false;
    renderCode();
    persist();
    renderDocs();
  }

  // ---- tabs of the open classes ----

  const isOpen = (f) => !f.closed;

  function renderDocs() {
    const strip = $('docs');
    const left = strip.scrollLeft;
    strip.replaceChildren($('home'));
    const home = document.body.dataset.tab === 'files';
    $('home').setAttribute('aria-current', home);
    let active = null;
    for (const f of state.files.filter(isOpen)) {
      const name = nameOf(f);
      const tab = document.createElement('div');
      tab.className = 'doc';
      const b = document.createElement('button');
      b.textContent = name;
      const on = !home && f.id === state.current;
      b.setAttribute('aria-current', on);
      if (!f.repo) describe(f);
      b.prepend(Elements.icon(f.kind || RepoLink.index?.kinds?.[f.repo]));
      b.classList.add(!f.repo ? 'draft' : f.changed ? 'changed' : 'same');
      b.title = f.repo ? (f.changed ? 'Changed: ' : 'Same as the repo: ') + f.repo
        : 'New, only on this page';
      b.onclick = () => edit(f);
      const x = document.createElement('button');
      x.className = 'x';
      x.textContent = '×';
      x.setAttribute('aria-label', 'Close ' + name);
      x.onclick = () => close(f);
      tab.onauxclick = (e) => { if (e.button === 1) close(f); };
      tab.append(b, x);
      strip.append(tab);
      if (on) active = tab;
    }
    strip.scrollLeft = left;
    active?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    window.Idea?.render();
  }

  function edit(f) {
    if (f.id !== state.current) open(f.id);
    showTab('blocks');
  }

  // Closing never loses work: drafts and changed classes stay in the
  // Workspace tab. Unchanged repo classes can be opened again.
  function close(f) {
    const tabs = state.files.filter(isOpen);
    const at = tabs.indexOf(f);
    const next = tabs[at + 1] || tabs[at - 1];
    f.closed = true;
    if (f.repo && !f.changed) state.files = state.files.filter((x) => x !== f);
    leave(f, next);
  }

  // Shows another tab, or the Workspace, when f was the one in the editor.
  function leave(f, next) {
    if (f.id !== state.current) {
      persist();
      renderDocs();
      renderSpace();
      return;
    }
    open(next ? next.id : null);
    if (!next) showTab('files');
    renderSpace();
  }

  // Tabs of the classes this one uses and of those that use it.
  function renderLinks(f, code) {
    const list = f ? elements() : [];
    const byName = new Map(list.map((i) => [i.name, i]));
    const own = f && nameOf(f);
    if (f) f.uses = [...RepoIndex.namesIn(code)];
    const uses = (f ? f.uses : []).filter((n) => n !== own).map((n) => byName.get(n)).filter(Boolean);
    // The page's own version of a class counts, not the one in the repo.
    const users = list.filter((i) => i.name !== own &&
      (i.file?.uses || RepoLink.index?.uses?.[i.path] || []).includes(own));
    const key = JSON.stringify([uses, users].map((l) => l.map((i) => i.path)));
    if ($('links').dataset.key === key) return; // keep the scroll
    $('links').dataset.key = key;
    $('nlinks').textContent = uses.length + users.length || '';
    for (const [id, items, label] of [['luses', uses, 'Uses '], ['lusers', users, 'Used by ']]) {
      const box = $(id);
      box.previousElementSibling.textContent = label + items.length +
        (items.length === 1 ? ' class' : ' classes');
      box.replaceChildren(...items.sort((a, b) => a.name.localeCompare(b.name)).map((i) => {
        const button = document.createElement('button');
        button.append(Elements.icon(i.kind), i.name);
        button.title = i.kind + ': ' + i.path;
        button.onclick = () => openElement(i);
        return button;
      }));
    }
    $('links').scrollTop = 0;
  }

  // What the right side shows: 'code', 'links', 'problems' or 'todo'.
  function showView(view) {
    if (window.Idea?.show(view)) return; // opens in a window below the code
    $('side').dataset.view = view;
    for (const b of $('views').children) b.setAttribute('aria-pressed', b.dataset.view === view);
  }
  for (const b of $('views').children) b.onclick = () => showView(b.dataset.view);
  showView('code');
  // The More menu opens under its button.
  $('morem').addEventListener('toggle', () => {
    const r = $('moreb').getBoundingClientRect();
    const m = $('morem');
    m.style.left = Math.max(4, r.right - m.offsetWidth) + 'px';
    m.style.top = Math.min(r.bottom + 2, innerHeight - m.offsetHeight - 4) + 'px';
  });

  let files = [];
  function renderCode() {
    const r = ForgeJava.generateFiles(java, ws, true);
    files = r.files;
    const f = current();
    if (f && files.length) {
      const code = JavaBlocks.plain(files[0].code);
      if (f.repo) f.changed = hash(code) !== f.base;
      f.path = RepoIndex.JAVA + files[0].path;
      f.kind = RepoIndex.kindOf(f.path, code);
    }
    setCode(files.length
      ? files.map((f) => f.code).join('\n// ----\n\n')
      : f ? '// Drag a "class" block in from Global triggers.' : '');
    $('path').textContent =
      files.map((f) => 'src/main/java/' + f.path).join(', ') +
      (f?.repo ? (f.changed ? '  (changed)' : '  (same as the repo)') : '');
    $('path').title = $('path').textContent;
    const warnings = RepoLink.check(ws, files, f?.repo);
    if (r.loose.length) {
      warnings.unshift(r.loose.length + ' block(s) outside a class are ignored');
    }
    renderLinks(f, files.length ? JavaBlocks.plain(files[0].code) : '');
    const [, pkg, name] = f?.path?.match(/java\/(.+)\/(\w+)\.java$/) || [];
    // Entities of the repo are checked too.
    const made = f?.made || (f?.kind === 'Entity' ? { kind: 'Entity', extra: {} } : null);
    NewElement.renderSteps(made, name, pkg?.replace(/\//g, '.'));
    $('warn').textContent = full ? 'Browser storage is full: Export now, changes are no longer saved' : '';
    Problems.update(f ? warnings : []);
    $('undo').disabled = !ws.getUndoStack().length;
    $('redo').disabled = !ws.getRedoStack().length;
  }

  ws.addChangeListener((e) => {
    // Folding is not an edit.
    if (loading || e.isUiEvent || e.element === 'collapsed' || !current()) return;
    current().blocks = Blockly.serialization.workspaces.save(ws);
    renderCode(); // finds out if a repo class changed
    persist();
    renderDocs();
  });

  // ---- new, duplicate, delete ----

  // made: what the New element dialog was asked for, see new-element.js.
  function add(blocks, made) {
    const f = { id: uid(), blocks, made };
    state.files.push(f);
    edit(f);
  }

  function rename(blocks, name) {
    const cls = blocks.blocks?.blocks?.find(
      (b) => b.type === 'forge_class');
    if (cls) cls.fields = { ...cls.fields, CLASS_NAME: name };
    const view = blocks.blocks?.blocks?.find((b) => b.type === 'java_class');
    if (!view) return;
    // The new name everywhere in the class, constructors included.
    const old = new RegExp('(?<![\\w$.])' + JavaBlocks.nameIn(view.fields.HEAD).replace(/\$/g, '\\$') + '(?![\\w$])', 'g');
    const walk = (b) => {
      for (const t of b.extraState?.t || []) {
        if (!t.f || t.c || t.f === 'PACKAGE' || t.f === 'IMPORTS') continue;
        b.fields[t.f] = b.fields[t.f].replace(old, name);
        if (t.r !== undefined) t.r = t.r.replace(old, name);
      }
      for (const i of Object.values(b.inputs || {})) if (i.block) walk(i.block);
      if (b.next?.block) walk(b.next.block);
    };
    walk(view);
  }

  function duplicate(f) {
    const copy = JSON.parse(JSON.stringify(f.blocks));
    rename(copy, freeName(nameOf(f) + 'Copy'));
    add(copy, f.made);
  }

  // Drafts are gone for good, repo classes go back to the repo's version.
  let asked = null;
  function askRemove(f) {
    asked = f;
    $('atext').textContent = f.repo ? 'Undo all your changes to ' + nameOf(f) + '?'
      : 'Delete ' + nameOf(f) + '?';
    $('ayes').textContent = f.repo ? 'Undo changes' : 'Delete';
    $('ask').showModal();
  }
  $('ano').onclick = () => $('ask').close();
  $('ayes').onclick = () => {
    $('ask').close();
    state.files = state.files.filter((f) => f !== asked);
    leave(asked, null);
  };

  // ---- the Workspace tab (elements.js) ----

  const { MOD } = Templates;
  const OUTSIDE = 'outside the mod';

  // Drafts saved before kinds existed: generate them once.
  function describe(f) {
    if (f.path) return;
    const tmp = new Blockly.Workspace();
    try {
      Blockly.serialization.workspaces.load(f.blocks, tmp, { recordUndo: false });
      const g = ForgeJava.generateFiles(java, tmp, false).files[0];
      f.path = RepoIndex.JAVA + (g ? g.path : nameOf(f) + '.java');
      f.kind = g ? RepoIndex.kindOf(f.path, g.code) : 'Class';
      f.uses = g ? [...RepoIndex.namesIn(g.code)] : [];
    } finally {
      tmp.dispose();
    }
  }

  function element(path, kind, file, events) {
    const pkg = path.slice(RepoIndex.JAVA.length, path.lastIndexOf('/'))
      .replace(/\//g, '.');
    return {
      key: file?.id || path,
      name: file ? nameOf(file) : path.split('/').pop().replace('.java', ''),
      kind,
      pkg: pkg === MOD ? '' : pkg.startsWith(MOD + '.')
        ? pkg.slice(MOD.length + 1) : OUTSIDE,
      title: (events?.length ? events.join(', ') + '\n' : '') + path,
      state: !file ? '' : !file.repo ? 'draft' : file.changed ? 'changed'
        : isOpen(file) ? 'open' : '',
      path,
      file,
    };
  }

  function elements() {
    const index = RepoLink.index;
    const mine = new Map(state.files.filter((f) => f.repo).map((f) => [f.repo, f]));
    const events = new Map((index?.handlers || [])
      .map((h) => [h.path, h.methods.map((m) => m.event)]));
    const out = [];
    for (const f of state.files) {
      if (!f.repo) describe(f);
      if (!f.repo) out.push(element(f.path, f.kind, f));
      // Changed here, but no longer (or not yet) in the linked repo.
      else if (!index?.javaFiles.includes(f.repo)) {
        out.push(element(f.repo, f.kind || 'Class', f));
      }
    }
    for (const path of index?.javaFiles || []) {
      // A snapshot written before kinds existed has none.
      const kind = index.kinds?.[path] || (events.has(path) ? 'Event' : 'Class');
      out.push(element(path, kind, mine.get(path), events.get(path)));
    }
    return out;
  }

  const openElement = (i) => (i.file ? edit(i.file) : RepoLink.openClass(i.path));

  Elements.init({
    items: elements,
    open: openElement,
    menu: (i) => [
      ['Open', () => openElement(i)],
      ['Duplicate', async () => {
        if (i.file) return duplicate(i.file);
        // Read from the repo first; its own tab is not wanted.
        if (!await RepoLink.openClass(i.path)) return;
        const f = current();
        duplicate(f);
        close(f);
      }],
      ['Copy path', () => navigator.clipboard.writeText(i.path).catch(() => {})],
      ...(i.file && isOpen(i.file) ? [['Close tab', () => close(i.file)]] : []),
      ...(i.state === 'draft' ? [['Delete…', () => askRemove(i.file)]] : []),
      ...(i.state === 'changed' ? [['Undo changes…', () => askRemove(i.file)]] : []),
    ],
  });

  // Drawn only while it is on screen.
  function renderSpace() {
    window.Idea?.render();
    if (document.body.dataset.tab === 'files') Elements.render();
  }
  $('home').onclick = () => showTab('files');

  NewElement.init({
    outside: OUTSIDE,
    packages: () => RepoLink.index?.packages || [],
    taken: (name, pkg) => {
      const path = RepoIndex.JAVA + (pkg + '.' + name).replace(/\./g, '/') + '.java';
      return elements().some((i) => i.path === path);
    },
    count: (n) => { // steps left, null when the class needs none
      const b = $('views').querySelector('[data-view=todo]');
      b.hidden = n === null;
      $('ntodo').textContent = n || '✓';
      $('ntodo').classList.toggle('left', n > 0);
      if (b.hidden && $('side').dataset.view === 'todo') showView('code');
    },
    showSteps: () => showView('todo'),
    create(made, name, pkg, text) {
      showView('code');
      if (text) return add(javaSheet(text), made);
      const blocks = sheet(name);
      blocks.blocks.blocks[0].fields.PACKAGE = pkg;
      add(blocks, made);
    },
    repoPath: RepoLink.classPath,
    openPath: RepoLink.openClass,
    copy,
    text: textOf,
    change,
    lang: () => RepoLink.index?.lang,
    refresh: () => { renderCode(); renderSpace(); },
  });

  // ---- undo, copy, download ----

  $('undo').onclick = () => ws.undo(false);
  $('redo').onclick = () => ws.undo(true);

  function copy(btn, text) {
    const label = btn.textContent;
    navigator.clipboard.writeText(text).then(
      () => { btn.textContent = 'Copied'; },
      () => { btn.textContent = 'Copy blocked'; });
    setTimeout(() => { btn.textContent = label; }, 1500);
  }
  $('copy').onclick = () => copy($('copy'), $('code').textContent);
  // textContent has no markers: they become spans in setCode.
  $('copypath').onclick = () => copy($('copypath'), files.map((f) => RepoIndex.JAVA + f.path).join('\n'));

  // Compile check: GitHub Actions (.github/workflows/blockly-compile.yml)
  // takes every file of the workspace as gzip+base64 JSON. The frame cannot
  // call GitHub, so the page copies the gh command to run in the repo.
  async function allFiles() {
    const tmp = new Blockly.Workspace();
    const out = [];
    for (const f of state.files) {
      if (f.repo && !f.changed) continue;
      tmp.clear();
      Blockly.serialization.workspaces.load(f.blocks, tmp, { recordUndo: false });
      for (const g of ForgeJava.generateFiles(java, tmp, false).files) {
        out.push({ path: g.path, code: g.code });
      }
    }
    tmp.dispose();
    return out;
  }
  async function gzipBase64(text) {
    const s = new Blob([text]).stream().pipeThrough(new CompressionStream('gzip'));
    const bytes = new Uint8Array(await new Response(s).arrayBuffer());
    let bin = '';
    for (let i = 0; i < bytes.length; i += 0x8000) {
      bin += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
    }
    return btoa(bin);
  }
  $('compile').onclick = async () => {
    const files = await allFiles();
    const payload = await gzipBase64(JSON.stringify(files));
    if (payload.length > 65000) {
      $('compile').textContent = 'Too big for one run';
      setTimeout(() => { $('compile').textContent = 'Compile on GitHub'; }, 2000);
      return;
    }
    copy($('compile'), 'gh workflow run blockly-compile.yml -R susu609/The8Dungeon -f payload=' +
      payload + ' && sleep 3 && gh run watch -R susu609/The8Dungeon --exit-status ' +
      '$(gh run list -R susu609/The8Dungeon -w blockly-compile.yml -L 1 --json databaseId -q ".[0].databaseId")');
  };

  // Downloads only work when the page is opened directly, not in a frame.
  const topLevel = window.top === window && !new URLSearchParams(location.search).has('ide');
  $('download').hidden = !topLevel;
  function save(name, text, type) {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([text], { type }));
    a.download = name;
    a.click();
  }
  $('download').onclick = () =>
    files.forEach((f) => save(f.path.split('/').pop(),
      f.code.replace(/\u0001[^\u0002]*\u0002|\u0004[^\u0005]*\u0005|[\u0003\u0006]/g, ''), 'text/x-java'));

  // ---- export / import ----

  let mode = '';
  function dialog(m) {
    mode = m;
    $('dtitle').textContent = m === 'export'
      ? 'Export workspace' : 'Import a JSON or a Java class (keeps your files)';
    $('dok').textContent = m === 'export'
      ? (topLevel ? 'Download .json' : 'Copy') : 'Import';
    $('dopen').hidden = m === 'export';
    $('dtext').value = m === 'export' ? JSON.stringify(state, null, 2) : '';
    $('dtext').readOnly = m === 'export';
    $('dmsg').textContent = '';
    $('dlg').showModal();
  }
  $('export').onclick = () => dialog('export');
  $('import').onclick = () => dialog('import');
  $('dclose').onclick = () => $('dlg').close();
  $('dopen').onclick = () => $('dfile').click();
  $('dfile').onchange = async () => {
    const f = $('dfile').files[0];
    if (f) $('dtext').value = await f.text();
    $('dfile').value = '';
  };

  function importText(text) {
    if (!/^\s*[{[]/.test(text)) { // a Java class
      add(javaSheet(text));
      return;
    }
    const data = JSON.parse(text);
    // Whole workspace, or one Blockly workspace save.
    const list = data?.files || (data?.blocks ? [{ blocks: data }] : null);
    if (!Array.isArray(list)) throw new Error('No files or blocks in this JSON.');
    let last = null;
    const good = [];
    for (const f of list) {
      if (!f?.blocks) continue;
      const file = { id: uid(), blocks: JavaBlocks.migrate(ForgeBlocks.migrate(f.blocks)) };
      // Try it first: a file with unknown blocks must not get into the list.
      const trial = new Blockly.Workspace();
      try {
        Blockly.serialization.workspaces.load(file.blocks, trial);
      } finally {
        trial.dispose();
      }
      good.push(file);
    }
    for (const file of good) {
      last = file;
      rename(last.blocks, freeName(nameOf(last))); // no duplicate classes
      state.files.push(last);
    }
    if (!last) throw new Error('No files or blocks in this JSON.');
    edit(last);
  }

  $('dok').onclick = () => {
    if (mode === 'export') {
      if (topLevel) {
        save('the8dungeon-blockly.json', $('dtext').value, 'application/json');
      } else {
        copy($('dok'), $('dtext').value);
      }
      return;
    }
    try {
      importText($('dtext').value);
      $('dlg').close();
    } catch (e) {
      $('dmsg').textContent = e.message;
    }
  };

  // ---- repo classes as blocks ----

  const clean = (text) => text.replace(/\r\n?/g, '\n').replace(/^\ufeff/, '');
  function hash(text) {
    let h = 5381;
    for (let i = 0; i < text.length; i++) h = (h * 33 ^ text.charCodeAt(i)) | 0;
    return text.length + ':' + h;
  }

  // Big classes open as an outline: functions folded.
  function javaSheet(text) {
    const cls = JavaParse.parse(text);
    const count = JSON.stringify(cls).split(/"type":"java_(?:stmt|member)"/).length;
    if (count > (PHONE.matches ? 30 : 80)) {
      const walk = (b) => {
        if (/^(event|function)$/.test(b.extraState.k) && b.inputs) b.collapsed = true;
        for (const i of Object.values(b.inputs || {})) if (i.block?.type === 'java_member') walk(i.block);
        if (b.next?.block) walk(b.next.block);
      };
      walk(cls);
    }
    return { blocks: { blocks: [{ ...cls, x: 30, y: 30 }] } };
  }

  // A repo class as text, with the changes made on this page.
  const printed = new WeakMap(); // blocks -> their Java
  async function textOf(path) {
    const f = state.files.find((x) => x.repo === path && x.changed);
    return f ? textOfFile(f) : clean(await RepoLink.source(path));
  }
  function textOfFile(f) {
    if (!printed.has(f.blocks)) {
      const tmp = new Blockly.Workspace();
      try {
        Blockly.serialization.workspaces.load(f.blocks, tmp, { recordUndo: false });
        printed.set(f.blocks, ForgeJava.generateFiles(java, tmp, false).files[0].code);
      } finally { tmp.dispose(); }
    }
    return printed.get(f.blocks);
  }

  // Edits a repo class as text, in a tab of its own that stays behind.
  async function change(path, edit) {
    const text = await textOf(path);
    const next = edit(text);
    if (next === text) return;
    const blocks = javaSheet(next); // throws before anything is touched
    let f = state.files.find((x) => x.repo === path);
    if (!f) {
      f = { id: uid(), repo: path, base: hash(clean(await RepoLink.source(path))) };
      state.files.push(f);
    }
    Object.assign(f, { blocks, changed: true, closed: false, uses: [...RepoIndex.namesIn(next)] });
    persist();
    renderDocs();
  }

  // Opens a repo class, and one of its methods if named.
  function showClass(path, text, method) {
    let f = state.files.find((x) => x.repo === path);
    if (!f) {
      f = { id: uid(), repo: path, changed: false, blocks: javaSheet(text),
        base: hash(clean(text)) };
      state.files.push(f);
    }
    edit(f);
    if (method) goTo(method);
  }

  const memberNamed = (name) => ws.getAllBlocks(false).find((b) =>
    /^(java_member|forge_function)$/.test(b.type) && b.getFieldValue('NAME') === name);
  function goTo(name) {
    const b = memberNamed(name);
    if (!b) return;
    for (let p = b; p; p = p.getSurroundParent()) p.setCollapsed(false);
    ws.centerOnBlock(b.id);
    Blockly.common.setSelected(b);
  }

  // Right-click on code: the functions and repo classes it names.
  JavaBlocks.links = (block) => {
    const code = block.src_.t.filter((t) => t.f && !t.c)
      .map((t) => block.getFieldValue(t.f)).join('\n').replace(/"(?:\\.|[^"\\])*"/g, '""');
    const out = new Map();
    for (const m of code.matchAll(/(?:\b([A-Z]\w*)\.)?(\w+)\s*\(/g)) {
      const path = m[1] && RepoLink.classPath(m[1]);
      if (path) out.set('Go to ' + m[1] + '.' + m[2], () => RepoLink.openClass(path, m[2]));
      else if (!m[1] && code[m.index - 1] !== '.' && memberNamed(m[2]) && memberNamed(m[2]) !== block) {
        out.set('Go to ' + m[2], () => goTo(m[2]));
      }
    }
    for (const m of code.matchAll(/(?<![\w.])[A-Z]\w*/g)) {
      const path = RepoLink.classPath(m[0]);
      if (path && path !== current()?.repo) out.set('Open ' + m[0], () => RepoLink.openClass(path));
    }
    return [...out].slice(0, 8);
  };

  function foldAll() {
    const list = ws.getAllBlocks(false).filter((b) => b.type === 'java_member'
      ? /^(event|function)$/.test(b.src_.k) && b.src_.t.some((t) => t.d && !t.ann)
      : /^forge_(function|event_handler)$/.test(b.type));
    const fold = list.some((b) => !b.isCollapsed());
    Blockly.Events.setGroup(true);
    list.forEach((b) => b.setCollapsed(fold));
    Blockly.Events.setGroup(false);
  }

  // ---- view buttons (own icons, tooltips) ----

  const ICONS = {
    center: '<circle cx="12" cy="12" r="7"/><circle cx="12" cy="12" r="2"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3"/>',
    zoomIn: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="M21 21l-5.5-5.5M10.5 7.5v6M7.5 10.5h6"/>',
    zoomOut: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="M21 21l-5.5-5.5M7.5 10.5h6"/>',
    reset: '<path d="M4 9V4h5M20 15v5h-5M4 4l6 6M20 20l-6-6"/>',
    fold: '<path d="M4 6h16M8 12h12M8 18h12M4 11v2M4 17v2"/>',
    tidy: '<path d="M4 5h10M4 10h16M4 15h8M4 20h13"/>',
  };
  const VIEW = [
    ['center', 'Center blocks', () => ws.scrollCenter()],
    ['zoomIn', 'Zoom in (Ctrl + wheel)', () => ws.zoomCenter(1)],
    ['zoomOut', 'Zoom out (Ctrl + wheel)', () => ws.zoomCenter(-1)],
    ['reset', 'Fit all blocks', () => ws.zoomToFit()],
    ['fold', 'Fold or unfold all functions', foldAll],
    ['tidy', 'Tidy up: line blocks up', () => ws.cleanUp()],
  ];
  for (const [icon, tip, run] of VIEW) {
    const b = document.createElement('button');
    b.className = 'ghost';
    b.dataset.tip = tip;
    b.setAttribute('aria-label', tip);
    b.innerHTML = '<svg viewBox="0 0 24 24">' + ICONS[icon] + '</svg>';
    b.onclick = run;
    $('zoom').append(b);
  }
  // Blockly's own trashcan stays (it is a drop target); give it a tooltip.
  const trash = document.querySelector('#blocks .blocklyTrash');
  if (trash) {
    // Own drawing in the same 47x60 box as Blockly's.
    const g = document.createElementNS('http://www.w3.org/2000/svg', 'g');
    g.setAttribute('class', 'trash-icon');
    // Blockly's picture comes from its server, which the page may not load:
    // drop it, and let a clear box take the mouse in its place.
    for (const el of trash.querySelectorAll('image, .blocklyTrashLid')) {
      el.style.setProperty('display', 'none', 'important');
      el.removeAttribute('href');
      el.removeAttributeNS('http://www.w3.org/1999/xlink', 'href');
    }
    const hit = document.createElementNS('http://www.w3.org/2000/svg', 'rect');
    for (const [k, v] of Object.entries({ width: 47, height: 60,
      fill: 'transparent' })) hit.setAttribute(k, v);
    trash.append(hit);
    g.innerHTML = '<path d="M8 18h31M18 18v-5h11v5"/>' +
      '<path d="M11 18l3 34h19l3-34"/><path d="M20 26v19M27 26v19"/>';
    trash.append(g);
    const t = document.createElementNS('http://www.w3.org/2000/svg', 'title');
    t.textContent = 'Trash: drop a block here to delete it; click to get deleted blocks back';
    trash.append(t);
  }

  // ---- layout: side by side or stacked, drag the gutter ----

  const LAYOUT = 'the8dungeon-blockly-layout';
  let layout = { vertical: false, size: { h: 42, v: 40 } };
  try { layout = { ...layout, ...JSON.parse(localStorage.getItem(LAYOUT)) }; }
  catch (e) {}

  const stacked = () => layout.vertical || !!window.Idea?.on;
  function applyLayout() {
    const v = stacked();
    $('split').classList.toggle('v', v);
    $('side').style.setProperty('--size', layout.size[v ? 'v' : 'h'] + '%');
    $('layout').textContent = 'Layout: ' + (v ? 'stacked' : 'side by side');
    try { localStorage.setItem(LAYOUT, JSON.stringify(layout)); } catch (e) {}
    Blockly.svgResize(ws);
  }
  $('layout').onclick = () => { layout.vertical = !layout.vertical; applyLayout(); };

  function resizeTo(x, y) {
    const r = $('split').getBoundingClientRect();
    const v = stacked();
    const pct = v ? (r.bottom - y) / r.height : (r.right - x) / r.width;
    layout.size[v ? 'v' : 'h'] = Math.round(Math.min(85, Math.max(15, pct * 100)));
    applyLayout();
  }
  $('gutter').onpointerdown = (e) => {
    $('gutter').setPointerCapture(e.pointerId);
    $('gutter').onpointermove = (m) => resizeTo(m.clientX, m.clientY);
  };
  $('gutter').onpointerup = () => { $('gutter').onpointermove = null; };
  $('gutter').onkeydown = (e) => {
    const k = stacked() ? 'v' : 'h';
    const d = { ArrowLeft: 2, ArrowUp: 2, ArrowRight: -2, ArrowDown: -2 }[e.key];
    if (!d) return;
    layout.size[k] = Math.min(85, Math.max(15, layout.size[k] + d));
    applyLayout();
  };
  new ResizeObserver(() => Blockly.svgResize(ws)).observe($('blocks'));
  applyLayout();

  // ---- panels: Workspace over the editor; Blocks / Code on phones ----

  function showTab(tab) {
    if (tab !== 'files' && !current()) tab = 'files'; // nothing to edit
    document.body.dataset.tab = tab;
    $('split').inert = tab === 'files';
    $('space').inert = tab !== 'files';
    for (const b of document.querySelectorAll('#tabs button')) {
      b.setAttribute('aria-pressed', b.dataset.tab === tab);
    }
    Blockly.hideChaff();
    if (tab === 'code' && lastSelected) showInCode(lastSelected);
    renderDocs();
    renderSpace();
    state.home = tab === 'files';
    persist();
  }
  for (const b of document.querySelectorAll('#tabs button')) {
    b.onclick = () => showTab(b.dataset.tab);
  }

  const toolbox = ws.getToolbox();
  let picking = false;
  function setPicking(on) {
    picking = on;
    if (!on) toolbox.clearSelection();
    $('blocks').classList.remove('picked');
    toolbox.setVisible(on || !PHONE.matches);
    $('pick').textContent = on ? 'Close' : 'Add block';
    $('pick').setAttribute('aria-expanded', on);
    Blockly.svgResize(ws);
  }
  $('pick').onclick = () => setPicking(!picking);
  ws.addChangeListener((e) => {
    if (!PHONE.matches || !picking) return;
    if (e.type === Blockly.Events.TOOLBOX_ITEM_SELECT) {
      const open = !!toolbox.getFlyout()?.isVisible();
      $('blocks').classList.toggle('picked', open);
      Blockly.svgResize(ws);
    } else if ((e.type === Blockly.Events.CREATE && !loading) ||
      (e.type === Blockly.Events.CLICK && e.targetType === 'workspace')) {
      setPicking(false); // block taken, or tapped away
      // Tapped, not dragged: it sits where the list was. Bring it into view.
      const made = e.type === Blockly.Events.CREATE && ws.getBlockById(e.blockId);
      if (made && !made.getParent() && !ws.isDragging()) {
        const v = ws.getMetricsManager().getViewMetrics(true);
        const xy = made.getRelativeToSurfaceXY();
        made.moveBy(v.left + v.width / 4 - xy.x, v.top + v.height / 2 - xy.y);
        made.bumpNeighbours();
      }
    }
  });

  function applyPhone() {
    setPicking(false);
  }
  PHONE.addEventListener('change', applyPhone);
  applyPhone();

  // Classes of the other tabs that differ from the repo, as text.
  async function draftSources() {
    const out = {};
    for (const f of state.files) {
      if (f === current() || (f.repo && !f.changed)) continue;
      try { out[f.path || f.id] = await textOfFile(f); } catch (e) {}
    }
    return out;
  }
  Suggest.init(ws, {
    code: () => ForgeJava.generateFiles(java, ws, true).files[0]?.code || '',
    path: () => current()?.repo || current()?.path,
    drafts: draftSources,
  });

  Pet.init(() => { window.Ide?.showCode?.(); showView('problems'); if (PHONE.matches) showTab('code'); });
  Problems.init(ws, {
    code: () => (current() && ForgeJava.generateFiles(java, ws, true).files[0]?.code) || '',
    path: () => current()?.repo || current()?.path,
    // Draws the code again when other words are underlined than before.
    mark(list) {
      const key = JSON.stringify(list.map((p) => [p.a, p.b, p.level, p.text]));
      if (key !== marked) setCode(shownCode);
    },
    count: (n) => Pet.news(n),
    show(id, at) {
      const block = ws.getBlockById(id);
      if (!block) return;
      for (let p = block; p; p = p.getSurroundParent()) p.setCollapsed(false);
      ws.centerOnBlock(id);
      Blockly.common.setSelected(block);
      if (PHONE.matches) { showTab('blocks'); return; }
      showView('code');
      const word = $('code').querySelector('[data-p="' + at + '"]');
      (word || $('code')).scrollIntoView({ block: 'center', inline: 'nearest' });
    },
    changed() {
      if (current()) current().blocks = Blockly.serialization.workspaces.save(ws);
      renderCode();
      persist();
      renderDocs();
    },
  });

  Mcp.init({
    ws,
    code: () => JavaBlocks.plain(ForgeJava.generateFiles(java, ws, false).files[0]?.code || ''),
    path: () => current()?.repo || current()?.path,
    textOf,
    openClass: RepoLink.openClass,
    addDraft: (blocks) => add(blocks),
    openDraft: (d) => edit(d.f),
    drafts: () => state.files.filter((f) => !f.repo).map((f) => ({ f, name: nameOf(f), code: () => textOfFile(f) })),
  });

  // ---- inside IntelliJ IDEA (ide.js) ----

  const sourceNow = async (path) => {
    try { return clean(await RepoLink.source(path)); } catch (e) { return null; }
  };
  // Classes edited in IDEA: tabs without changes of their own follow.
  async function follow() {
    let mine = false;
    for (const f of [...state.files]) {
      if (!f.repo) continue;
      const text = await sourceNow(f.repo);
      const same = text !== null && hash(text) === f.base;
      f.stale = !same;
      if (same || f.changed) continue;
      f.stale = false;
      mine ||= f === current();
      if (text === null) { // deleted there
        state.files = state.files.filter((x) => x !== f);
        continue;
      }
      try { Object.assign(f, { blocks: javaSheet(text), base: hash(text), kept: false }); } catch (e) { /* half typed: next time */ mine = false; }
    }
    if (mine) {
      const { scrollX, scrollY } = ws;
      open(current()?.id ?? null);
      ws.scroll(scrollX, scrollY);
    }
    if (!current()) showTab('files');
    renderDocs();
    renderSpace();
  }

  // Why a class may not be written without asking, or ''.
  async function clash(f) {
    const text = await sourceNow(f.repo || f.path);
    if (!f.repo) return text === null ? '' : nameOf(f) + ' already exists in the project. Replace it?';
    if (text === null) return nameOf(f) + ' was deleted in IDEA. Create it again?';
    return hash(text) === f.base ? '' : nameOf(f) + ' was also changed in IDEA. Replace that version? ' +
      (window.Project?.linked ? 'IDEA keeps it in Local History.' : 'Ctrl+Z there brings it back.');
  }
  // Writes a class into the project. Its blocks are kept, so that blocks
  // from the toolbox come back as they are.
  async function saveClass(f, write) {
    describe(f);
    if (f.repo && f.path !== f.repo) {
      throw new Error('Rename a class in IDEA (Shift+F6), so that other classes follow. Here it must stay ' + f.repo.split('/').pop());
    }
    const text = textOfFile(f);
    await write(f.path, text);
    Object.assign(f, { repo: f.path, base: hash(text), changed: false, stale: false,
      kept: f.blocks.blocks?.blocks.length > 1 || /"type":"(?!java_)/.test(JSON.stringify(f.blocks)) });
    persist();
  }
  // Where the words of a block stand in its file: [from, to] for each piece
  // of a line, without the blocks inside it, as setCode() lights them up.
  function partsOf(id) {
    const out = [];
    const open = [];
    let at = 0;
    for (const part of (files[0]?.code || '').split(/(\u0001[^\u0002]*\u0002|\u0003|\u0004[^\u0005]*\u0005|\u0006)/)) {
      if (part[0] === '\u0001') open.push(part.slice(1, -1));
      else if (part === '\u0003') open.pop();
      else if (!/^[\u0004\u0006]/.test(part)) {
        for (const s of part.split(/(\s*\n\s*|^\s+|\s+$)/)) {
          if (s.trim() && open.at(-1) === id) out.push([at, at + s.length]);
          at += s.length;
        }
      }
    }
    return out;
  }

  // Name of the method a block stands in, or ''.
  function memberOf(id) {
    for (let b = ws.getBlockById(id); b; b = b.getSurroundParent()) {
      if (/^(java_member|forge_function|forge_event_handler)$/.test(b.type)) return b.getFieldValue('NAME') || '';
    }
    return '';
  }

  window.Workspace = {
    follow, clash, saveClass, partsOf, showView,
    current,
    // What to save: the class shown, and with it every changed one. Other
    // drafts wait until they are opened, so that no file comes unasked.
    unsaved() {
      const shown = document.body.dataset.tab !== 'files' && current();
      const all = state.files.filter((f) => (f.repo ? f.changed : f === shown));
      return { now: all.find((f) => f === shown), all };
    },
    changed: () => state.files.filter((f) => f.repo && f.changed),
    refresh: () => { renderCode(); renderDocs(); renderSpace(); },
    elements,
    open: openElement,
    layout: applyLayout,
    onSelect(run) {
      ws.addChangeListener((e) => {
        if (e.type === Blockly.Events.SELECTED && e.newElementId) run(e.newElementId, memberOf(e.newElementId));
      });
    },
    onEdit(run) {
      ws.addChangeListener((e) => { if (!loading && !e.isUiEvent && e.element !== 'collapsed') run(); });
    },
    // The block to light up in the code: under the mouse, or else selected.
    onLight(run) {
      const tell = () => {
        const id = (hoverOn && hovered) || Blockly.getSelected()?.id;
        const block = id && ws.getBlockById(id);
        run(block ? id : null, block ? block.getColour() : '');
      };
      ws.getParentSvg().addEventListener('mouseover', tell);
      ws.getParentSvg().addEventListener('mouseleave', tell);
      ws.addChangeListener((e) => { if (e.type === Blockly.Events.SELECTED) tell(); });
      return tell;
    },
    resize: () => Blockly.svgResize(ws),
  };

  RepoLink.init({ onChange: () => { renderCode(); renderSpace(); }, showClass });

  const start = state.home ?? true;
  open(state.current);
  showTab(start ? 'files' : 'blocks');
  window.Idea?.start();
}

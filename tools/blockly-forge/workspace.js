/*
 * Workspace page: several handler files, each one saved Blockly
 * workspace. The whole set lives in localStorage and can be exported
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
      { kind: 'label', text: 'For classes opened from the repo' }, ...JavaBlocks.TOOLBOX]),
    { kind: 'sep' },
    { kind: 'category', name: 'Block procedures', categorystyle: 'block',
      contents: [cat('Actions', 'block', mc('blockactions')),
        cat('Data', 'block', mc('blockdata')),
        cat('Energy & fluid', 'block', mc('energyandfluid'))] },
    cat('Command parameters', 'commands', mc('commands')),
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
  const PHONE = matchMedia('(max-width:760px),(max-height:500px)');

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
    zoom: { controls: false, wheel: true, startScale: PHONE.matches ? 0.7 : 0.9 },
  });

  // Dropdown menus may use the whole page, not only the block area.
  Blockly.DropDownDiv.setBoundsElement(document.body);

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
      if (s?.files?.length) {
        s.files.forEach((f) => ForgeBlocks.migrate(f.blocks));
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
  const current = () => state.files.find((f) => f.id === state.current);

  // Repo classes without changes are not saved: they can be opened again.
  let full = false; // browser storage refused the last save
  function persist() {
    const keep = state.files.filter((f) => !f.repo || f.changed);
    const at = keep.some((f) => f.id === state.current) ? state.current : keep[0]?.id;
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

  const KEYWORDS = new Set(('abstract boolean break byte case catch char class ' +
    'continue default do double else enum extends final finally float for if ' +
    'implements import instanceof int interface long new null package private ' +
    'protected public return short static super switch this throw throws true ' +
    'false try void while var record').split(' '));
  const esc = (t) => t.replace(/&/g, '&amp;').replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
  const TOKEN = /(\/\/[^\n]*|\/\*[^]*?\*\/)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(@[\w.]+)|(\b\d[\w.]*)|([A-Za-z_]\w*)(?=\s*\()|([A-Za-z_]\w*)/g;

  function highlight(code) {
    let out = '';
    let last = 0;
    let prevWord = '';
    for (const m of code.matchAll(TOKEN)) {
      out += esc(code.slice(last, m.index));
      last = m.index + m[0].length;
      const t = esc(m[0]);
      let cls = '';
      if (m[1]) cls = 'c';
      else if (m[2]) cls = 's';
      else if (m[3]) cls = 'a';
      else if (m[4]) cls = 'n';
      else if (m[5]) cls = KEYWORDS.has(m[5]) ? 'k'
        : (code[m.index - 1] === ' ' &&
          (prevWord === 'void' || /^[A-Z]/.test(prevWord))) ? 'f' : '';
      else if (KEYWORDS.has(m[6])) cls = 'k';
      out += cls ? '<span class="' + cls + '">' + t + '</span>' : t;
      if (m[5] || m[6]) prevWord = m[5] || m[6];
    }
    return out + esc(code.slice(last));
  }

  // Text with block markers -> coloured HTML; each block's text sits in
  // <span class="blk" data-b="id"> so hovering the block can light it up.
  // Its own words sit in <span class="own">, so that the blocks inside it
  // stay unlit; line indents are left out.
  function setCode(text) {
    let html = '';
    let inComment = false; // the text of a comment is a field of its own
    const show = (t) => (inComment || /^(\/\/|\/\*+|\*+\/)$/.test(t.trim())
      ? '<span class="c">' + esc(t) + '</span>' : highlight(t));
    const parts = text.split(
      /(\u0001[^\u0002]*\u0002|\u0003|\u0004[^\u0005]*\u0005|\u0006)/);
    for (const part of parts) {
      if (part[0] === '\u0001') {
        html += '<span class="blk" data-b="' + esc(part.slice(1, -1)) + '">';
      } else if (part[0] === '\u0004') {
        const name = part.slice(1, -1).split(':').pop();
        inComment = name === 'DOC';
        html += '<span class="fld" style="--fc:' +
          (FIELD_COLOURS[name] || '#888') + '">';
      } else if (part === '\u0003' || part === '\u0006') {
        html += '</span>';
        inComment = false;
      }
      else {
        html += part.split(/(\s*\n\s*|^\s+|\s+$)/).map((s) =>
          s.trim() ? '<span class="own">' + show(s) + '</span>' : s).join('');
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
    loading = true;
    ws.clear();
    Blockly.serialization.workspaces.load(
      ForgeBlocks.migrate(current().blocks), ws, { recordUndo: false });
    ws.clearUndo();
    loading = false;
    persist();
    renderFiles();
    renderCode();
  }

  function renderFiles() {
    $('files').innerHTML = '';
    for (const f of state.files) {
      const li = document.createElement('li');
      const b = document.createElement('button');
      b.textContent = nameOf(f) + '.java';
      b.setAttribute('aria-current', f.id === state.current);
      b.classList.toggle('changed', !!f.repo && !!f.changed);
      b.title = f.repo ? (f.changed ? 'Changed: ' : 'Same as the repo: ') + f.repo : 'New class';
      b.onclick = () => { open(f.id); showTab('blocks'); };
      li.append(b);
      $('files').append(li);
    }
  }

  let files = [];
  function renderCode() {
    const r = ForgeJava.generateFiles(java, ws, true);
    files = r.files;
    const f = current();
    if (f?.repo && files.length) f.changed = hash(JavaBlocks.plain(files[0].code)) !== f.base;
    $('del').textContent = f?.repo ? 'Close' : 'Delete';
    setCode(files.length
      ? files.map((f) => f.code).join('\n// ----\n\n')
      : '// Drag a "class … when … do" block in from Events.');
    $('path').textContent =
      files.map((f) => 'src/main/java/' + f.path).join(', ') +
      (f?.repo ? (f.changed ? '  (changed)' : '  (same as the repo)') : '');
    const warnings = RepoLink.check(ws, files, f?.repo);
    if (full) warnings.unshift('Browser storage is full: Export now, changes are no longer saved');
    if (r.loose.length) {
      warnings.unshift(r.loose.length + ' block(s) outside a class are ignored');
    }
    $('warn').innerHTML = '';
    for (const w of warnings) {
      const d = document.createElement('div');
      d.textContent = w;
      $('warn').append(d);
    }
    $('bar').classList.toggle('has-warn', warnings.length > 0);
    $('undo').disabled = !ws.getUndoStack().length;
    $('redo').disabled = !ws.getRedoStack().length;
  }

  ws.addChangeListener((e) => {
    // Folding is not an edit.
    if (loading || e.isUiEvent || e.element === 'collapsed') return;
    current().blocks = Blockly.serialization.workspaces.save(ws);
    renderCode(); // finds out if a repo class changed
    persist();
    renderFiles();
  });

  // ---- file buttons ----

  $('new').onclick = () => {
    const f = { id: uid(), blocks: sheet(freeName('Handler')) };
    state.files.push(f);
    open(f.id);
    showTab('blocks');
  };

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

  $('dup').onclick = () => {
    const copy = JSON.parse(JSON.stringify(current().blocks));
    rename(copy, freeName(nameOf(current()) + 'Copy'));
    const f = { id: uid(), blocks: copy };
    state.files.push(f);
    open(f.id);
    showTab('blocks');
  };

  $('del').onclick = () => {
    const f = current();
    if (f.repo && !f.changed) return remove();
    $('atext').textContent = f.repo ? 'Close ' + nameOf(f) + '.java and lose your changes?'
      : 'Delete ' + nameOf(f) + '.java?';
    $('ayes').textContent = f.repo ? 'Close it' : 'Delete';
    $('ask').showModal();
  };
  $('ano').onclick = () => $('ask').close();
  $('ayes').onclick = () => { $('ask').close(); remove(); };
  function remove() {
    state.files = state.files.filter((f) => f.id !== state.current);
    if (!state.files.length) {
      state.files.push({ id: uid(), blocks: sheet('WelcomeHandler') });
    }
    open(state.files[0].id);
  }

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
  $('copypath').onclick = () => copy($('copypath'), $('path').textContent);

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
  const topLevel = window.top === window;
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
      const f = { id: uid(), blocks: javaSheet(text) };
      state.files.push(f);
      open(f.id);
      showTab('blocks');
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
      const file = { id: uid(), blocks: ForgeBlocks.migrate(f.blocks) };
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
    open(last.id);
    showTab('blocks');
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

  function hash(text) {
    let h = 5381;
    for (let i = 0; i < text.length; i++) h = (h * 33 ^ text.charCodeAt(i)) | 0;
    return text.length + ':' + h;
  }

  // Big classes open as an outline: functions folded.
  function javaSheet(text) {
    const cls = JavaParse.parse(text);
    const count = JSON.stringify(cls).split('"extraState"').length;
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

  // Opens a repo class, and one of its methods if named.
  function showClass(path, text, method) {
    let f = state.files.find((x) => x.repo === path);
    if (!f) {
      f = { id: uid(), repo: path, changed: false, blocks: javaSheet(text),
        base: hash(text.replace(/\r\n?/g, '\n').replace(/^\ufeff/, '')) };
      state.files.push(f);
    }
    open(f.id);
    showTab('blocks');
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
      if (path && path !== current().repo) out.set('Open ' + m[0], () => RepoLink.openClass(path));
    }
    return [...out].slice(0, 8);
  };

  function foldAll() {
    const list = ws.getAllBlocks(false).filter((b) => b.type === 'java_member'
      ? /^(event|function)$/.test(b.src_.k) && b.src_.t.some((t) => t.d)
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
    // Own drawing over Blockly's sprite (hidden by CSS); same 47x60 box.
    const g = document.createElementNS('http://www.w3.org/2000/svg', 'g');
    g.setAttribute('class', 'trash-icon');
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

  function applyLayout() {
    const v = layout.vertical;
    $('split').classList.toggle('v', v);
    $('side').style.setProperty('--size', layout.size[v ? 'v' : 'h'] + '%');
    $('layout').textContent = 'Layout: ' + (v ? 'stacked' : 'side by side');
    try { localStorage.setItem(LAYOUT, JSON.stringify(layout)); } catch (e) {}
    Blockly.svgResize(ws);
  }
  $('layout').onclick = () => { layout.vertical = !layout.vertical; applyLayout(); };

  function resizeTo(x, y) {
    const r = $('split').getBoundingClientRect();
    const v = layout.vertical;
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
    const k = layout.vertical ? 'v' : 'h';
    const d = { ArrowLeft: 2, ArrowUp: 2, ArrowRight: -2, ArrowDown: -2 }[e.key];
    if (!d) return;
    layout.size[k] = Math.min(85, Math.max(15, layout.size[k] + d));
    applyLayout();
  };
  new ResizeObserver(() => Blockly.svgResize(ws)).observe($('blocks'));
  applyLayout();

  // ---- phone: Files / Blocks / Code tabs, block list on demand ----

  function showTab(tab) {
    document.body.dataset.tab = tab;
    for (const b of document.querySelectorAll('#tabs button')) {
      b.setAttribute('aria-pressed', b.dataset.tab === tab);
    }
    Blockly.hideChaff();
    if (tab === 'code' && lastSelected) showInCode(lastSelected);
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
    const home = PHONE.matches ? $('jsontools') : document.querySelector('header');
    home.append($('export'), $('import'));
    setPicking(false);
  }
  PHONE.addEventListener('change', applyPhone);
  applyPhone();
  showTab('blocks');

  RepoLink.init({ onChange: renderCode, showClass });

  if (!current()) state.current = state.files[0].id;
  open(state.current);
}

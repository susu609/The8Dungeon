/*
 * Links the page to the mod repo through a RepoIndex:
 * - snapshot: blockly/repo-index.json and repo-sources.json in the Claude
 *   project files, written by snapshot.js from a commit of main;
 * - local: a repo folder the viewer picks on their computer.
 * The local folder wins while the page is open.
 */
{
  const $ = (id) => document.getElementById(id);
  const SNAPSHOT = 'blockly/repo-index.json';
  const SOURCES = 'blockly/repo-sources.json';
  const BASE = RepoIndex.JAVA + 'net/susu609/the8dungeon/';

  let index = null;
  let sources = {}; // path -> text
  let onChange = () => {};
  let showClass = () => {};

  function render() {
    const s = index?.source;
    $('rsrc').textContent = !index ? 'Not linked'
      : s.kind === 'local' ? 'Local folder: ' + s.name
        : 'main ' + s.commit.slice(0, 7) + ' (' + s.date.slice(0, 10) + ')';
    $('rlist').hidden = !index;
    if (!index) return onChange();
    $('rsum').textContent = 'Classes (' + index.javaFiles.length + ')';
    renderList();
    onChange();
  }

  // Every class, by package; the box filters by class or event name.
  function renderList() {
    const events = new Map(index.handlers.map((h) => [h.path, h.methods.map((m) => m.event)]));
    const want = $('rfind').value.trim().toLowerCase();
    const list = $('rhandlers');
    list.innerHTML = '';
    let last = null;
    for (const path of index.javaFiles) {
      const name = path.split('/').pop().replace('.java', '');
      const evs = events.get(path);
      if (want && !(name + ' ' + (evs || []).join(' ')).toLowerCase().includes(want)) continue;
      const pkg = path.slice(BASE.length, path.lastIndexOf('/')).replace(/\//g, '.') || 'the8dungeon';
      if (pkg !== last) {
        const head = document.createElement('li');
        head.className = 'pkg';
        head.textContent = last = pkg;
        list.append(head);
      }
      const li = document.createElement('li');
      const el = document.createElement('button');
      el.textContent = name;
      el.classList.toggle('ev', !!evs);
      el.title = evs ? evs.join(', ') : path;
      el.onclick = () => openClass(path);
      li.append(el);
      list.append(li);
    }
    if (!list.children.length) {
      const li = document.createElement('li');
      li.className = 'pkg';
      li.textContent = 'No match';
      list.append(li);
    }
  }

  // Snapshot sources are read once, when the first class is opened.
  let reading = null;
  async function readSources() {
    const files = await window.claude.use('files');
    const parts = [];
    for (let offset = 0, size = 1; offset < size;) {
      const r = await files.read(SOURCES, { offset, length: 1 << 20 });
      size = r.size;
      if (!r.bytes.length) break;
      parts.push(r.bytes);
      offset += r.bytes.length;
    }
    const data = JSON.parse(await new Blob(parts).text());
    if (index?.source.kind === 'snapshot') sources = data.files;
  }
  async function source(path) {
    if (!(path in sources) && index.source.kind === 'snapshot') {
      reading ??= readSources();
      try { await reading; } finally { reading = null; }
    }
    if (!(path in sources)) throw new Error('No source for ' + path);
    return sources[path];
  }
  async function openClass(path, method) {
    const before = $('rsrc').textContent;
    $('rsrc').textContent = 'Opening ' + path.split('/').pop() + '…';
    try {
      showClass(path, await source(path), method);
      $('rsrc').textContent = before;
    } catch (e) {
      $('rsrc').textContent = 'Could not open it: ' + (e.code || e.message);
    }
  }
  // Path of a repo class by its simple name.
  const classPath = (name) => index?.javaFiles.find((p) => p.endsWith('/' + name + '.java'));

  async function loadSnapshot() {
    const files = await window.claude?.use?.('files');
    if (!files) return false;
    $('rsnap').hidden = false;
    $('rsrc').textContent = 'Loading snapshot…';
    try {
      const r = await files.read(SNAPSHOT);
      index = JSON.parse(new TextDecoder().decode(r.bytes));
      sources = {};
    } catch (e) {
      $('rsrc').textContent = e.code === 'not_found'
        ? 'No snapshot yet' : 'Snapshot failed: ' + (e.code || e.message);
      return false;
    }
    render();
    return true;
  }

  async function loadFolder(fileList) {
    const files = {};
    let name = '';
    $('rsrc').textContent = 'Reading folder…';
    for (const f of fileList) {
      const parts = f.webkitRelativePath.split('/');
      name = parts[0];
      const path = parts.slice(1).join('/');
      if (RepoIndex.wanted(path)) files[path] = await f.text();
    }
    if (!Object.keys(files).length) {
      $('rsrc').textContent = 'No mod sources in that folder';
      return;
    }
    sources = files;
    index = RepoIndex.build(files, { kind: 'local', name });
    render();
  }

  // Warnings for the generated files against the repo.
  function check(ws, generated, repoPath) {
    if (!index) return [];
    const out = [];
    for (const f of generated) {
      const path = RepoIndex.JAVA + f.path;
      if (path !== repoPath && index.javaFiles.includes(path)) {
        out.push(f.path.split('/').pop() + ' already exists in the repo');
      }
      const pkg = f.path.slice(0, f.path.lastIndexOf('/')).replace(/\//g, '.');
      if (!index.packages.includes(pkg)) out.push('New package ' + pkg);
    }
    const missingKey = (key) => {
      const missing = ['en_us', 'vi_vn'].filter((l) => !(key in index.lang[l]));
      if (missing.length) out.push('Key ' + key + ' missing in ' + missing.join(', '));
    };
    // Whole keys written in existing code; "a.susu609." + id is not one.
    for (const f of generated) {
      const code = JavaBlocks.plain(f.code);
      for (const m of code.matchAll(/translatable\(\s*"([\w.]*susu609[\w.]*\w)"\s*[,)]/g)) {
        if (f.view) missingKey(m[1]);
      }
    }
    for (const b of ws.getAllBlocks(false)) {
      if (b.type !== 'forge_send_message') continue;
      if (b.getFieldValue('MODE') !== 'KEY') continue;
      missingKey(b.getFieldValue('TEXT'));
    }
    return [...new Set(out)];
  }

  function init(handlers) {
    onChange = handlers.onChange;
    showClass = handlers.showClass;
    $('rfind').oninput = renderList;
    $('rfolder').onclick = () => $('rdir').click();
    $('rdir').onchange = async () => {
      await loadFolder($('rdir').files);
      $('rdir').value = '';
    };
    $('rsnap').onclick = loadSnapshot;
    loadSnapshot();
  }

  window.RepoLink = { init, check, openClass, classPath, get index() { return index; } };
}

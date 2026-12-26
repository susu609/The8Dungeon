/*
 * Links the page to the mod repo through a RepoIndex:
 * - snapshot: blockly/repo-index.json and repo-sources.json in the Claude
 *   project files, written by snapshot.js from a commit of main;
 * - local: a repo folder the viewer picks on their computer;
 * - project: the folder of the mod, read and written (project.js);
 * - ide: the project open in IntelliJ IDEA (ide.js).
 * The local folder wins while the page is open.
 */
{
  const $ = (id) => document.getElementById(id);
  const SNAPSHOT = 'blockly/repo-index.json';
  const SOURCES = 'blockly/repo-sources.json';

  let index = null;
  let sources = {}; // path -> text
  let onChange = () => {};
  let showClass = () => {};

  function render() {
    const s = index?.source;
    $('rsrc').textContent = !index ? 'Not linked'
      : s.kind === 'ide' ? 'Project in IDEA: ' + s.name
      : s.kind === 'project' ? 'Project folder: ' + s.name
      : s.kind === 'local' ? 'Local folder: ' + s.name
        : 'main ' + s.commit.slice(0, 7) + ' (' + s.date.slice(0, 10) + ')';
    onChange();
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
  // Every source at hand: path -> text. Empty when not linked.
  async function allSources() {
    const any = index?.javaFiles[0];
    if (any) try { await source(any); } catch (e) {}
    return sources;
  }
  async function openClass(path, method) {
    const before = $('rsrc').textContent;
    $('rsrc').textContent = 'Opening ' + path.split('/').pop() + '…';
    try {
      showClass(path, await source(path), method);
      $('rsrc').textContent = before;
      return true;
    } catch (e) {
      $('rsrc').textContent = 'Could not open it: ' + (e.code || e.message);
      return false;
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
    use(files, { kind: 'local', name });
  }
  function use(files, meta) {
    sources = files;
    index = RepoIndex.build(files, meta);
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
      if (!/^(forge_send_message|cmd_reply)$/.test(b.type)) continue;
      if (b.getFieldValue('MODE') !== 'KEY') continue;
      missingKey(b.getFieldValue('TEXT'));
    }
    return [...new Set(out)];
  }

  function init(handlers) {
    onChange = handlers.onChange;
    showClass = handlers.showClass;
    $('rfolder').onclick = () => (window.Project?.can ? Project.choose() : $('rdir').click());
    $('rdir').onchange = async () => {
      await loadFolder($('rdir').files);
      $('rdir').value = '';
    };
    $('rsnap').onclick = loadSnapshot;
    loadSnapshot();
  }

  window.RepoLink = { init, use, check, source, allSources, openClass, classPath, get index() { return index; } };
}

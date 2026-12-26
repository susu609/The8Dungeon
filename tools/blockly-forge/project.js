/*
 * Works in the folder of the mod itself: classes are read from it, Save
 * writes them back, and files edited elsewhere (IntelliJ IDEA) are taken over.
 * Needs the folder access of Chrome or Edge, and the page opened by itself:
 * from tools/blockly-forge, not inside claude.ai. Elsewhere "Open folder"
 * only reads (repo-link.js).
 */
{
  const $ = (id) => document.getElementById(id);
  const OWN = 'tools/blockly-forge/my-blocks.json';
  const LOOK = 4000; // ms between looks at the folder
  const can = !!window.showDirectoryPicker && window.top === window && !Ide.inside;

  // Where the mod is. A page may not open a path by itself, but the person can
  // paste it into the window that asks for the folder. Opened as a file, the
  // page stands in that folder; else it is where IDEA keeps its projects.
  function placeOf(href) {
    const m = href.match(/^file:\/\/(\/.+)\/tools\/blockly-forge\//);
    if (!m) return '%USERPROFILE%\\IdeaProjects\\The8Dungeon';
    const path = decodeURIComponent(m[1]);
    return /^\/[A-Za-z]:/.test(path) ? path.slice(1).replace(/\//g, '\\') : path;
  }
  const PLACE = placeOf(location.href);

  let root = null; // the folder, once it may be used
  let files = {}; // path -> text, with \n
  let times = {}; // path -> when it was changed
  let crlf = new Set(); // paths whose lines end with \r\n
  let busy = Promise.resolve(); // one look or save at a time
  const inTurn = (run) => (busy = busy.then(run, run));

  // ---- the folder is kept for the next visit ----

  const base = (run) => new Promise((done, fail) => {
    const r = indexedDB.open('the8dungeon-blockly', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('folder');
    r.onerror = () => fail(r.error);
    r.onsuccess = () => {
      const t = r.result.transaction('folder', 'readwrite');
      const q = run(t.objectStore('folder'));
      t.oncomplete = () => { r.result.close(); done(q.result); };
      t.onerror = () => fail(t.error);
    };
  });
  const remember = (dir) => base((s) => s.put(dir, 'mod')).catch(() => {});
  const remembered = () => base((s) => s.get('mod')).catch(() => null);

  // ---- files ----

  async function folderOf(path, create) {
    let dir = root;
    for (const part of path.split('/').slice(0, -1)) dir = await dir.getDirectoryHandle(part, { create });
    return dir;
  }
  async function readOne(path) {
    try {
      const handle = await (await folderOf(path)).getFileHandle(path.split('/').pop());
      return await handle.getFile();
    } catch (e) {
      if (e.name === 'NotFoundError') return null;
      throw e;
    }
  }
  async function take(path, file) {
    const text = await file.text();
    if (text.includes('\r\n')) crlf.add(path); else crlf.delete(path);
    files[path] = text.replace(/\r\n/g, '\n');
    times[path] = file.lastModified;
  }
  async function write(path, text) {
    const handle = await (await folderOf(path, true)).getFileHandle(path.split('/').pop(), { create: true });
    const out = await handle.createWritable();
    await out.write(crlf.has(path) ? text.replace(/\n/g, '\r\n') : text);
    await out.close();
    files[path] = text;
    times[path] = (await handle.getFile()).lastModified;
  }

  // Reads what is new or changed since the last look. True if anything was.
  async function look() {
    const seen = new Set();
    let any = false;
    const one = async (path, file) => {
      seen.add(path);
      if (times[path] === file.lastModified) return;
      const before = files[path];
      await take(path, file);
      any ||= files[path] !== before;
    };
    const walk = async (dir, path) => {
      const jobs = [];
      for await (const [name, h] of dir.entries()) {
        const p = path + name;
        if (h.kind === 'directory') jobs.push(walk(h, p + '/'));
        else if (RepoIndex.wanted(p)) jobs.push(h.getFile().then((f) => one(p, f)));
      }
      await Promise.all(jobs);
    };
    await walk(await folderOf(RepoIndex.JAVA), RepoIndex.JAVA);
    for (const lang of ['en_us', 'vi_vn']) {
      const file = await readOne(RepoIndex.LANG + lang + '.json');
      if (file) await one(RepoIndex.LANG + lang + '.json', file);
    }
    for (const path of Object.keys(files)) {
      if (seen.has(path)) continue;
      delete files[path];
      delete times[path];
      any = true;
    }
    return any;
  }
  const use = () => RepoLink.use(files, { kind: 'project', name: root.name });

  async function refresh() {
    if (!root || document.hidden) return;
    try {
      if (!await look()) return;
    } catch (e) {
      if (e.name !== 'NotReadableError') lost(e); // being written: next time
      return;
    }
    use();
    await Workspace.follow();
    buttons();
  }

  // ---- open ----

  async function open(dir) {
    root = dir;
    files = {};
    times = {};
    crlf = new Set();
    try {
      await look();
    } catch (e) {
      root = null;
      Ide.note(e.name === 'NotFoundError' ? dir.name + ' has no src/main/java. Choose the folder of the mod.' : 'Could not read the folder: ' + e.message);
      return;
    }
    const own = await readOne(OWN);
    OwnBlocks.link(own ? await own.text() : '', (text) => inTurn(() => write(OWN, text)).then(() => { delete files[OWN]; }, lost));
    remember(dir);
    use();
    await Workspace.follow();
    $('save').hidden = false;
    $('rfolder').textContent = 'Open folder';
    $('rplace').hidden = true;
    buttons();
  }
  async function choose() {
    let dir = null;
    const old = $('rfolder').dataset.again && await remembered();
    try {
      if (old && await old.requestPermission({ mode: 'readwrite' }) === 'granted') dir = old;
      else {
        await navigator.clipboard.writeText(PLACE).catch(() => {});
        dir = await showDirectoryPicker({ id: 'the8dungeon', mode: 'readwrite' });
      }
    } catch (e) {
      if (e.name !== 'AbortError') Ide.note('Could not open the folder: ' + e.message);
      return;
    }
    delete $('rfolder').dataset.again;
    await inTurn(() => open(dir));
  }
  function lost(e) {
    root = null;
    $('save').hidden = $('saveall').hidden = true;
    $('rfolder').dataset.again = 'yes';
    $('rfolder').textContent = 'Open folder again';
    Ide.note('The folder can no longer be used: ' + e.message);
  }

  // ---- save ----

  function buttons() {
    if (!root) return;
    const { now, all } = Workspace.unsaved();
    $('save').disabled = !now;
    $('saveall').hidden = all.length < 2 && !(all.length && !now);
    $('saveall').textContent = 'Save all (' + all.length + ')';
  }
  const save = (list) => inTurn(async () => {
    if (!root || !list.length) return;
    try { await look(); } catch (e) { lost(e); return; }
    use(); // so that a class changed in IDEA is asked about
    await Ide.saveEach(list, write);
    use();
    Workspace.refresh();
    buttons();
  });

  if (can) {
    $('rplace').hidden = false;
    $('rplace').querySelector('code').textContent = PLACE;
    $('save').dataset.tip = 'Write this class into the project (Ctrl+S)';
    $('save').onclick = () => { const f = Workspace.unsaved().now; if (f) save([f]); };
    $('saveall').onclick = () => save(Workspace.unsaved().all);
    addEventListener('keydown', (e) => {
      if (!root || !(e.ctrlKey || e.metaKey) || e.key.toLowerCase() !== 's') return;
      e.preventDefault();
      document.activeElement?.blur?.(); // ends the edit of a field
      setTimeout(() => $('save').click());
    }, true);
    new MutationObserver(buttons).observe($('docs'), { childList: true });
    addEventListener('focus', () => inTurn(refresh));
    setInterval(() => inTurn(refresh), LOOK);
    remembered().then(async (dir) => {
      if (!dir || root) return;
      if (await dir.queryPermission({ mode: 'readwrite' }) === 'granted') { inTurn(() => open(dir)); return; }
      $('rfolder').dataset.again = 'yes';
      $('rfolder').textContent = 'Open ' + dir.name + ' again';
    });
  }

  window.Project = { can, placeOf, choose, saveAll: () => save(Workspace.changed()), get linked() { return !!root; } };
}

/*
 * Works in the folder of the mod itself: classes are read from it, Save
 * writes them back, and files edited elsewhere (IntelliJ IDEA) are taken over.
 * Two ways to the folder, both a "disk" below:
 * - the page was started by the run configuration "Blockly" in IDEA: the
 *   project is there at once (BlocklyServer.java);
 * - the page was opened as a file: the folder access of Chrome or Edge, where
 *   the browser allows it.
 * Inside claude.ai and elsewhere "Open folder" only reads (repo-link.js).
 */
{
  const $ = (id) => document.getElementById(id);
  const OWN = 'tools/blockly-forge/my-blocks.json';
  const LOOK = 4000; // ms between looks at the folder
  let can = !!window.showDirectoryPicker && window.top === window && !Ide.inside;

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

  let root = null; // the disk, once it may be used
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

  // ---- disks: { name, list() -> Map path -> { time, text() }, read(path),
  //      write(path, text) -> time } ----

  function folderDisk(root) {
    async function folderOf(path, create) {
      let dir = root;
      for (const part of path.split('/').slice(0, -1)) dir = await dir.getDirectoryHandle(part, { create });
      return dir;
    }
    const entry = (file) => ({ time: file.lastModified, text: () => file.text() });
    async function read(path) {
      try {
        const handle = await (await folderOf(path)).getFileHandle(path.split('/').pop());
        return entry(await handle.getFile());
      } catch (e) {
        if (e.name === 'NotFoundError') return null;
        throw e;
      }
    }
    return {
      name: root.name,
      read,
      async list() {
        const out = new Map();
        const walk = async (dir, path) => {
          const jobs = [];
          for await (const [name, h] of dir.entries()) {
            const p = path + name;
            if (h.kind === 'directory') jobs.push(walk(h, p + '/'));
            else if (RepoIndex.wanted(p)) jobs.push(h.getFile().then((f) => out.set(p, entry(f))));
          }
          await Promise.all(jobs);
        };
        await walk(await folderOf(RepoIndex.JAVA), RepoIndex.JAVA);
        for (const lang of ['en_us', 'vi_vn']) {
          const path = RepoIndex.LANG + lang + '.json';
          const file = await read(path);
          if (file) out.set(path, file);
        }
        return out;
      },
      async write(path, text) {
        const handle = await (await folderOf(path, true)).getFileHandle(path.split('/').pop(), { create: true });
        const out = await handle.createWritable();
        await out.write(text);
        await out.close();
        return (await handle.getFile()).lastModified;
      },
    };
  }

  function serverDisk() {
    const at = (path) => 'api/file?path=' + encodeURIComponent(path);
    const good = (r) => { if (r.ok) return r; throw new Error('the project answered ' + r.status); };
    const disk = {
      name: '',
      async read(path) {
        const r = await fetch(at(path));
        return r.status === 404 ? null : { time: +good(r).headers.get('X-Time'), text: () => r.text() };
      },
      async list() {
        const [name, ...lines] = (await good(await fetch('api/files')).text()).split('\n');
        disk.name = name;
        return new Map(lines.map((l) => {
          const [time, path] = l.split('\t');
          return [path, { time: +time, text: async () => good(await fetch(at(path))).text() }];
        }));
      },
      async write(path, text) {
        return +good(await fetch(at(path), { method: 'PUT', body: text })).headers.get('X-Time');
      },
    };
    return disk;
  }

  // ---- files ----

  async function write(path, text) {
    times[path] = await root.write(path, crlf.has(path) ? text.replace(/\n/g, '\r\n') : text);
    files[path] = text;
  }

  // Reads what is new or changed since the last look. True if anything was.
  async function look() {
    const seen = await root.list();
    let any = false;
    await Promise.all([...seen].map(async ([path, file]) => {
      if (times[path] === file.time) return;
      const text = await file.text();
      const plain = text.replace(/\r\n/g, '\n');
      if (plain !== text) crlf.add(path); else crlf.delete(path);
      any ||= files[path] !== plain;
      files[path] = plain;
      times[path] = file.time;
    }));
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
    if (document.hidden) return;
    if (!root) {
      if (server) await openServer(); // started again?
      return;
    }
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

  async function open(disk) {
    root = disk;
    files = {};
    times = {};
    crlf = new Set();
    try {
      await look();
    } catch (e) {
      root = null;
      if (e.name === 'NotAllowedError') return refused();
      Ide.note(e.name === 'NotFoundError' ? disk.name + ' has no src/main/java. Choose the folder of the mod.' : 'Could not read the folder: ' + e.message);
      return false;
    }
    const own = await root.read(OWN);
    OwnBlocks.link(own ? await own.text() : '', (text) => inTurn(() => write(OWN, text)).then(() => { delete files[OWN]; }, lost));
    use();
    await Workspace.follow();
    $('save').hidden = false;
    $('rfolder').textContent = 'Open folder';
    $('rplace').hidden = true;
    buttons();
    return true;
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
      if (e.name === 'NotAllowedError' || e.name === 'SecurityError') refused();
      else if (e.name !== 'AbortError') Ide.note('Could not open the folder: ' + e.message);
      return;
    }
    delete $('rfolder').dataset.again;
    if (await inTurn(() => open(folderDisk(dir)))) remember(dir);
  }
  // The browser, or whoever runs the computer, forbids it. Reading may do.
  function refused() {
    can = false;
    $('rplace').textContent = 'This browser may not write to folders. In IDEA, choose Blockly beside the green ▶ and press it: the page then opens with the project. Open folder still works for reading.';
    $('rplace').hidden = false;
    Ide.note('This browser may not write to folders. Start the page with ▶ Blockly in IDEA.');
  }

  // ---- started from IDEA ----

  let server = false;
  async function openServer() {
    try {
      if (!(await fetch('api/files')).ok) return;
    } catch (e) { return; }
    server = true;
    $('rfolder').hidden = true;
    if (await open(serverDisk())) $('note').textContent = '';
  }
  function lost(e) {
    root = null;
    $('save').hidden = $('saveall').hidden = true;
    if (server) {
      $('rsrc').textContent = 'Stopped. Press ▶ Blockly in IDEA.';
      Ide.note('Blockly was stopped in IDEA. Press ▶ there; your changes are still here.');
      return;
    }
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

  function setUp() {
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
  }
  async function begin() {
    if (Ide.inside || window.top !== window) return;
    const local = /^(localhost|127\.0\.0\.1)$/.test(location.hostname);
    if (local) await inTurn(openServer);
    if (server || can) setUp();
    if (server || !can) return;
    $('rplace').hidden = false;
    $('rplace').querySelector('code').textContent = PLACE;
    const dir = await remembered();
    if (!dir || root) return;
    if (await dir.queryPermission({ mode: 'readwrite' }) === 'granted') { inTurn(() => open(folderDisk(dir))); return; }
    $('rfolder').dataset.again = 'yes';
    $('rfolder').textContent = 'Open ' + dir.name + ' again';
  }
  begin();

  window.Project = { get can() { return can; }, placeOf, choose, saveAll: () => save(Workspace.changed()), get linked() { return !!root; } };
}

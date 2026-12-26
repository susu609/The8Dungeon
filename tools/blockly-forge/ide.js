/*
 * The page above the Java editor of IntelliJ IDEA (tools/blockly-idea). The
 * plugin opens index.html?ide and calls IdeHost.start with a function that
 * sends text to it. The editor below shows the code: an edit of the blocks is
 * written there at once, and the code of a block is lit up there. A draft has
 * no file yet, so the page shows its code until it is saved.
 */
{
  const $ = (id) => document.getElementById(id);
  const CODE = 'the8dungeon-blockly-ide-code';
  const inside = new URLSearchParams(location.search).has('ide');
  let send = null;
  let files = {}; // path -> text, as in IDEA now
  let name = '';
  let wanted = null; // class to show once the project is read
  let ready = false;
  let codeOn = false; // the code of the page is shown as well
  const waiting = new Map(); // id -> [done, fail]
  let last = 0;
  let showCode = () => {};
  let light = () => {};
  let below = null; // the class in the editor

  const call = (op, args) => new Promise((done, fail) => {
    waiting.set(++last, [done, fail]);
    send(JSON.stringify({ id: last, op, ...args }));
  });

  let noteTimer = 0;
  function note(text) {
    $('note').textContent = text;
    clearTimeout(noteTimer);
    noteTimer = setTimeout(() => { $('note').textContent = ''; }, 5000);
  }

  const ask = (text) => new Promise((done) => {
    const box = $('clash');
    $('cltext').textContent = text;
    box.returnValue = '';
    box.onclose = () => done(box.returnValue === 'ok');
    box.showModal();
  });

  // Asks before a class that was changed elsewhere too is written over.
  async function saveEach(list, write) {
    const done = [];
    let wrong = '';
    try {
      for (const f of list) {
        const why = await Workspace.clash(f);
        if (why && !await ask(why)) continue;
        await Workspace.saveClass(f, write);
        done.push(f.path.split('/').pop());
      }
    } catch (e) { wrong = e.message; }
    if (wrong || done.length) note(wrong || 'Saved ' + done.join(', '));
    return done;
  }
  async function save(list) {
    const done = await saveEach(list, async (path, text) => {
      await call('save', { path, text });
      files[path] = text;
    });
    if (done.length) RepoLink.use(files, { kind: 'ide', name });
    Workspace.refresh();
    buttons();
    if (done.length) sameClass();
  }

  // Writes the edited class into the editor, soon after each edit.
  const QUIET = 150;
  let edited = null; // the class edited since it was opened; what was left before waits for Save
  let writeTimer = 0;
  let writing = false;
  let indexTimer = 0;
  function writeSoon() {
    clearTimeout(writeTimer);
    writeTimer = setTimeout(write, QUIET);
  }
  async function write() {
    const f = Workspace.current();
    if (!send || !f?.repo || !f.changed || writing) return;
    writing = true;
    try {
      if (await Workspace.clash(f)) return; // Save asks
      await Workspace.saveClass(f, async (path, text) => {
        await call('write', { path, text });
        files[path] = text;
      });
    } catch (e) { note(e.message); return; } finally { writing = false; }
    Workspace.refresh();
    light();
    clearTimeout(indexTimer);
    indexTimer = setTimeout(() => RepoLink.use(files, { kind: 'ide', name }), 1500);
  }

  // A class chosen in the page is opened in IDEA too.
  function sameClass() {
    const path = document.body.dataset.tab !== 'files' && Workspace.current()?.repo;
    if (!ready || !path || path === below || !files[path]) return;
    below = path;
    call('show', { path }).catch((e) => note(e.message));
  }

  function buttons() {
    const f = Workspace.current();
    if (f?.repo && f.changed && edited === f) writeSoon();
    document.body.classList.toggle('code', codeOn || !!(f && !f.repo));
    const others = Workspace.changed().filter((x) => x !== f);
    $('save').disabled = !f || (f.repo && !f.changed);
    $('saveall').hidden = !others.length;
    $('saveall').textContent = 'Save all (' + (others.length + ($('save').disabled ? 0 : 1)) + ')';
  }

  const show = async (path) => {
    below = path;
    if (!files[path]) return note('Only classes under src/main/java can be shown as blocks');
    if (Workspace.current()?.repo === path && document.body.dataset.tab !== 'files') return;
    await RepoLink.openClass(path);
  };

  async function start(sender) {
    if (send) return;
    send = sender;
    const project = await call('load');
    ({ files, name } = project);
    OwnBlocks.link(project.own, (text) => call('own', { text }).catch((e) => note(e.message)));
    RepoLink.use(files, { kind: 'ide', name });
    await Workspace.follow();
    // Before any tool runs, so that a draft it makes stays in front.
    for (let path; wanted && wanted !== path;) await show(path = wanted);
    ready = true;
    buttons();
  }

  window.IdeHost = {
    start,
    // Answer of the plugin to a call.
    reply(id, value, error) {
      const [done, fail] = waiting.get(id) || [];
      waiting.delete(id);
      if (error) fail?.(new Error(error)); else done?.(value);
    },
    // Files that were edited, made or deleted (null) in IDEA.
    async changed(now) {
      let any = false;
      for (const [path, text] of Object.entries(now)) {
        if (files[path] === (text ?? undefined)) continue;
        any = true;
        if (text === null) delete files[path]; else files[path] = text;
      }
      if (!any || !ready) return;
      RepoLink.use(files, { kind: 'ide', name });
      await Workspace.follow();
      buttons();
    },
    // A tool that an AI calls through the plugin.
    async tool(id, tool, args) {
      while (!ready) await new Promise((done) => setTimeout(done, 100));
      note('AI: ' + tool.replace(/_/g, ' '));
      const { text, error } = await Mcp.run(tool, args);
      call('answer', { for: id, text, error });
    },
    open(path) { if (ready) show(path); else wanted = path; },
  };

  if (inside) {
    document.body.classList.add('ide');
    for (const id of ['rfolder', 'compile']) $(id).hidden = true;
    document.querySelector('header').prepend($('docs'));
    try { codeOn = localStorage.getItem(CODE) === 'on'; } catch (e) {}
    const toggle = Object.assign(document.createElement('button'), { className: 'ghost', textContent: 'More' });
    const apply = () => {
      buttons();
      toggle.setAttribute('aria-pressed', codeOn);
      Workspace.resize();
    };
    toggle.dataset.tip = 'Show or hide problems, related classes and what is left to finish';
    toggle.id = 'codeb';
    const set = (on) => {
      codeOn = on;
      try { localStorage.setItem(CODE, codeOn ? 'on' : 'off'); } catch (e) {}
      apply();
    };
    toggle.onclick = () => set(!codeOn);
    showCode = () => set(true);
    $('layout').after(toggle);
    apply();
    const hide = Object.assign(document.createElement('button'), { className: 'ghost', textContent: 'Hide', id: 'hideb' });
    hide.dataset.tip = 'Hide the blocks (Ctrl+Alt+Shift+Y brings them back)';
    hide.onclick = () => call('hide');
    document.querySelector('header').append(hide);
    $('save').hidden = false;
    $('save').dataset.tip = 'Write this class into the project (Ctrl+S)';
    const saveNow = () => { if (!$('save').disabled) save([Workspace.current()]); };
    $('save').onclick = saveNow;
    IdeHost.save = () => {
      document.activeElement?.blur?.(); // ends the edit of a field
      setTimeout(saveNow);
    };
    $('saveall').onclick = () => save([...new Set([Workspace.current(), ...Workspace.changed()])]
      .filter((f) => f && (!f.repo || f.changed)));
    addEventListener('keydown', (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
        e.preventDefault();
        IdeHost.save();
      }
    }, true);
    // The class may be another one, or have changed.
    new MutationObserver(() => {
      const open = document.body.classList.contains('code');
      buttons();
      sameClass();
      if (open !== document.body.classList.contains('code')) Workspace.resize();
    }).observe($('docs'), { childList: true });
    buttons();
    Workspace.onEdit(() => { edited = Workspace.current(); buttons(); });
    // The code of the block under the mouse, or of the selected one.
    let lit = '';
    light = Workspace.onLight((id, colour) => {
      const f = Workspace.current();
      if (!send || !f?.repo || f.changed) return;
      const parts = id ? Workspace.partsOf(id) : [];
      const ask = JSON.stringify([f.repo, parts, colour]);
      if (ask === lit) return;
      lit = ask;
      call('light', { path: f.repo, parts, colour });
    });
    Workspace.onSelect((id) => {
      const f = Workspace.current();
      const at = f?.repo && !f.changed && Workspace.partsOf(id)[0]?.[0];
      if (send && at >= 0) call('reveal', { path: f.repo, at });
    });
    Object.defineProperty(navigator, 'clipboard', { value: { writeText: (text) => call('copy', { text }) } });
  }
  window.Ide = { inside, note, saveEach, showCode: () => showCode() };
}

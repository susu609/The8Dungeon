/*
 * Links the page to the mod repo through a RepoIndex:
 * - snapshot: blockly/repo-index.json in the Claude project files,
 *   written by snapshot.js from a commit of main;
 * - local: a repo folder the viewer picks on their computer.
 * The local folder wins while the page is open.
 */
{
  const $ = (id) => document.getElementById(id);
  const GITHUB = 'https://github.com/susu609/The8Dungeon/blob/';
  const SNAPSHOT = 'blockly/repo-index.json';

  let index = null;
  let sources = {}; // path -> text, local folder only
  let onChange = () => {};
  let showSource = () => {};

  function render() {
    const s = index?.source;
    $('rsrc').textContent = !index ? 'Not linked'
      : s.kind === 'local' ? 'Local folder: ' + s.name
        : 'main ' + s.commit.slice(0, 7) + ' (' + s.date.slice(0, 10) + ')';
    $('rlist').hidden = !index;
    if (!index) return onChange();
    $('rsum').textContent = 'Event handlers (' + index.handlers.length + ')';
    $('rhandlers').innerHTML = '';
    for (const h of index.handlers) {
      const li = document.createElement('li');
      const el = document.createElement(s.kind === 'local' ? 'button' : 'a');
      el.textContent = h.class;
      el.title = h.methods.map((m) => m.event).join(', ');
      if (s.kind === 'local') {
        el.onclick = () => showSource(h.path, sources[h.path]);
      } else {
        el.href = GITHUB + s.commit + '/' + h.path;
        el.target = '_blank';
        el.rel = 'noopener';
      }
      li.append(el);
      $('rhandlers').append(li);
    }
    onChange();
  }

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
  function check(ws, generated) {
    if (!index) return [];
    const out = [];
    for (const f of generated) {
      const path = RepoIndex.JAVA + f.path;
      if (index.javaFiles.includes(path)) {
        out.push(f.path.split('/').pop() + ' already exists in the repo');
      }
      const pkg = f.path.slice(0, f.path.lastIndexOf('/')).replace(/\//g, '.');
      if (!index.packages.includes(pkg)) out.push('New package ' + pkg);
    }
    for (const b of ws.getAllBlocks(false)) {
      if (b.type !== 'forge_send_message') continue;
      if (b.getFieldValue('MODE') !== 'KEY') continue;
      const key = b.getFieldValue('TEXT');
      const missing = ['en_us', 'vi_vn'].filter((l) => !(key in index.lang[l]));
      if (missing.length) {
        out.push('Key ' + key + ' missing in ' + missing.join(', '));
      }
    }
    return out;
  }

  function init(handlers) {
    onChange = handlers.onChange;
    showSource = handlers.showSource;
    $('rfolder').onclick = () => $('rdir').click();
    $('rdir').onchange = async () => {
      await loadFolder($('rdir').files);
      $('rdir').value = '';
    };
    $('rsnap').onclick = loadSnapshot;
    loadSnapshot();
  }

  window.RepoLink = { init, check, get index() { return index; } };
}

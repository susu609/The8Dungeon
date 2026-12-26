/*
 * The page drawn as an IntelliJ IDEA window: project tree at the left, tabs,
 * the blocks above the Java editor, tool windows below, a status bar. This is
 * how the plugin looks in the real IDEA (?ide), for people who only have the
 * web page. It moves and dresses what the page already has; workspace.js
 * still does the work. Phones and ?ide keep their own layout.
 *
 * Loaded first in the body, so that the page is never drawn the other way.
 */
{
  const $ = (id) => document.getElementById(id);
  const STORE = 'the8dungeon-blockly-idea';
  const inIde = new URLSearchParams(location.search).has('ide');
  const small = matchMedia('(max-width:760px),(max-height:500px) and (pointer:coarse)'); // PHONE in workspace.js
  let view = { plain: false, tool: 'project', blocks: true, open: ['', 'src'], wide: 270, high: 220 };
  try { view = { ...view, ...JSON.parse(localStorage.getItem(STORE)) }; } catch (e) {}
  const keep = () => { try { localStorage.setItem(STORE, JSON.stringify(view)); } catch (e) {} };

  let on = false;
  const wanted = () => !inIde && !small.matches && !view.plain;
  const dress = () => {
    on = wanted();
    document.body.classList.toggle('idea', on);
    document.body.classList.toggle('noblocks', on && !view.blocks);
  };
  dress();

  const el = (tag, cls, text) => {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  };

  // ---- tool window at the bottom: problems, related, to finish ----

  let win = '';
  const WINDOWS = { problems: 'Problems', links: 'Related', todo: 'To finish' };
  function showWindow(name) {
    win = name;
    $('win').hidden = !win;
    $('win').dataset.view = win;
    $('wintitle').textContent = WINDOWS[win] || '';
    for (const b of document.querySelectorAll('#stripe [data-win]')) {
      b.setAttribute('aria-pressed', b.dataset.win === win);
    }
  }
  // The code always shows, so the other views open below it.
  function show(name) {
    if (!on) return false;
    if (name !== 'code') showWindow(name);
    return true;
  }

  // ---- left: project tree or changed classes ----

  const SRC = 'src';
  let toolbar = ''; // what the tree was drawn from
  let shownPath = null;

  function showTool(name) {
    view.tool = name;
    keep();
    $('tool').hidden = !name;
    for (const b of document.querySelectorAll('#stripe [data-tool]')) {
      b.setAttribute('aria-pressed', b.dataset.tool === name);
    }
    toolbar = '';
    renderNow();
  }

  function line(depth, fold, sign, name, state, more) {
    const li = el('li');
    const b = el('button', state);
    b.style.paddingInlineStart = 4 + depth * 16 + 'px';
    b.append(el('s', fold), sign, el('span', '', name));
    if (more) b.append(el('em', '', more));
    if (fold) b.setAttribute('aria-expanded', fold === 'down');
    li.append(b);
    $('tree').append(li);
    return b;
  }
  const folder = (src) => {
    const i = el('i', 'dir' + (src ? ' src' : ''));
    i.innerHTML = '<svg viewBox="0 0 16 16"><path d="M1.500 4.500v8a1 1 0 0 0 1 1h11a1 1 0 0 0 1-1v-7a1 1 0 0 0-1-1H8L6.300 2.500H2.500a1 1 0 0 0-1 1z"/></svg>';
    return i;
  };
  const worst = (items) => (items.some((i) => i.state === 'changed') ? 'changed'
    : items.some((i) => i.state === 'draft') ? 'draft' : '');

  function fileLine(depth, i, current, more) {
    const b = line(depth, '', Elements.icon(i.kind), i.name, i.state, more);
    b.setAttribute('aria-current', i.path === current);
    b.title = i.title;
    b.onclick = () => Workspace.open(i);
    b.oncontextmenu = (e) => { e.preventDefault(); Elements.menu(b, i); };
  }

  function renderTool(items, current) {
    const tree = $('tree');
    const top = tree.scrollTop;
    const project = view.tool === 'project';
    $('tooltitle').textContent = project ? 'Project' : 'Commit';
    $('stool').hidden = !project;
    $('changes').hidden = project;
    tree.replaceChildren();
    if (!project) {
      const mine = items.filter((i) => /draft|changed/.test(i.state));
      $('changesay').textContent = mine.length
        ? window.Project?.linked ? 'Not in the project yet. Open a class and press Save; then commit it in IDEA.'
          : 'Kept in this browser only. Export takes them out.'
        : 'Nothing new or changed. Classes you make or edit are listed here.';
      $('changeout').hidden = !mine.length || (window.Project?.linked && !mine.some((i) => i.state === 'changed'));
      $('changeout').textContent = window.Project?.linked ? 'Save changed classes' : 'Export';
      for (const state of ['changed', 'draft']) {
        const some = mine.filter((i) => i.state === state);
        if (!some.length) continue;
        tree.append(el('li', 'group', (state === 'changed' ? 'Changes ' : 'New classes ') + some.length));
        for (const i of some) fileLine(0, i, current, i.pkg);
      }
      return;
    }
    const open = new Set(view.open);
    const fold = (key, depth, src, name, state, more) => {
      const b = line(depth, open.has(key) ? 'down' : 'right', folder(src), name, state, more);
      b.onclick = () => {
        if (!open.delete(key)) open.add(key);
        view.open = [...open];
        keep();
        toolbar = '';
        renderNow();
        tree.children[[...tree.children].findIndex((x) => x.firstChild.dataset.key === key)]?.firstChild.focus();
      };
      b.dataset.key = key;
      return open.has(key);
    };
    if (!fold('', 0, false, RepoLink.index?.source.name || 'The8Dungeon', worst(items))) return;
    if (!fold(SRC, 1, true, 'src/main/java', worst(items))) return;
    // Packages first, then classes, each by name.
    const byName = (a, b) => a.name.localeCompare(b.name);
    const walk = (pkg, depth, inside) => {
      const next = new Map();
      for (const i of inside) {
        if (i.pkg === pkg) continue;
        const name = i.pkg.slice(pkg ? pkg.length + 1 : 0).split('.')[0];
        next.set(name, [...(next.get(name) || []), i]);
      }
      for (const [name, some] of [...next].sort(([a], [b]) => a.localeCompare(b))) {
        const full = pkg ? pkg + '.' + name : name;
        if (fold('p.' + full, depth, false, name, worst(some))) walk(full, depth + 1, some);
      }
      for (const i of inside.filter((x) => x.pkg === pkg).sort(byName)) fileLine(depth, i, current);
    };
    if (fold('mod', 2, false, 'net.susu609.the8dungeon', worst(items))) walk('', 3, items);
    tree.scrollTop = top;
  }

  // Opens the branches above the class in the editor, as "Always select
  // opened file" does.
  function reveal(item) {
    const open = new Set([...view.open, '', SRC, 'mod']);
    const parts = item.pkg ? item.pkg.split('.') : [];
    for (let n = 1; n <= parts.length; n++) open.add('p.' + parts.slice(0, n).join('.'));
    view.open = [...open];
    keep();
  }

  // ---- editor: line numbers, caret line, inspection mark ----

  let caret = 0; // offset in the code
  function placeCaret(at) {
    caret = at;
    const before = $('code').textContent.slice(0, at).split('\n');
    $('split').style.setProperty('--caret', (before.length - 1) * 20 + 'px');
    $('at').textContent = before.length + ':' + (before.at(-1).length + 1);
    const old = $('lines').querySelector('.on');
    if (old) old.className = '';
    const now = $('lines').firstChild?.children[before.length - 1];
    if (now) now.className = 'on';
  }
  let count = 0;
  function renderLines() {
    const n = $('code').textContent.replace(/\n$/, '').split('\n').length;
    if (n !== count) {
      count = n;
      const box = el('div');
      for (let i = 1; i <= n; i++) box.append(el('b', '', i));
      $('lines').replaceChildren(box);
    }
    placeCaret(Math.min(caret, $('code').textContent.length));
    $('lines').scrollTop = $('code').scrollTop;
  }
  function clicked(e) {
    if (!on) return;
    const r = document.caretRangeFromPoint?.(e.clientX, e.clientY);
    if (!r || !$('code').contains(r.startContainer)) return;
    const all = document.createRange();
    all.selectNodeContents($('code'));
    all.setEnd(r.startContainer, r.startOffset);
    placeCaret(all.toString().length);
  }

  // ---- status bar ----

  let member = '';
  function renderStatus(item) {
    const nav = $('crumbs');
    const parts = ['The8Dungeon'];
    if (item) parts.push('src', 'main', 'java', ...item.path.split('/').slice(3, -1), item.name);
    if (item && member) parts.push(member + '()');
    nav.replaceChildren(...parts.map((p) => el('span', '', p)));
    $('status').classList.toggle('none', !item);
  }

  // ---- drawing ----

  let timer = 0;
  const render = () => { if (on && !timer) timer = requestAnimationFrame(() => { timer = 0; renderNow(); }); };
  function renderNow() {
    if (!on || !window.Workspace) return;
    const items = Workspace.elements();
    const f = document.body.dataset.tab === 'files' ? null : Workspace.current();
    const item = (f && items.find((i) => i.file === f)) || null;
    const path = item?.path || null;
    if (path !== shownPath) {
      shownPath = path;
      caret = member = '';
      if (item) reveal(item);
      toolbar = '';
      requestAnimationFrame(() => $('tree').querySelector('[aria-current=true]')?.scrollIntoView({ block: 'nearest' }));
    }
    const key = JSON.stringify([view.tool, path, RepoLink.index?.source, items.map((i) => [i.path, i.name, i.state, i.kind])]);
    if (key !== toolbar) {
      toolbar = key;
      if (view.tool) renderTool(items, path);
      const n = items.filter((i) => /draft|changed/.test(i.state)).length;
      $('nchange').textContent = n || '';
    }
    const s = RepoLink.index?.source;
    $('branch').hidden = s?.kind !== 'snapshot';
    if (s?.commit) {
      $('branch').lastChild.textContent = 'main ' + s.commit.slice(0, 7);
      $('branch').title = 'The page reads the mod as it was at this commit, ' + s.date.slice(0, 10);
    }
    const todo = document.querySelector('#views [data-view=todo]');
    $('stodo').hidden = todo.hidden;
    if (win === 'todo' && todo.hidden) showWindow('');
    renderStatus(item);
    renderLines();
  }
  function renderMark() {
    const n = $('nprob');
    const mark = $('mark');
    mark.className = n.className || 'fine';
    mark.textContent = n.textContent;
    mark.title = (n.title || '') + '. Click for the list';
    $('sprob').className = n.className;
  }

  // ---- search everywhere: Shift twice ----

  let found = [];
  let at = 0;
  function search() {
    const want = $('gtext').value.trim().toLowerCase();
    const score = (i) => {
      const n = i.name.toLowerCase();
      const humps = i.name.replace(/[^A-Z0-9]/g, '').toLowerCase();
      return n === want ? 0 : n.startsWith(want) ? 1 : humps.startsWith(want) ? 2
        : n.includes(want) ? 3 : i.title.toLowerCase().includes(want) ? 4 : 9;
    };
    found = Workspace.elements().map((i) => [score(i), i]).filter(([s]) => s < 9)
      .sort(([a, x], [b, y]) => a - b || x.name.localeCompare(y.name)).slice(0, 60).map(([, i]) => i);
    at = 0;
    $('glist').replaceChildren(...found.map((i, n) => {
      const li = el('li', i.state);
      li.setAttribute('role', 'option');
      li.id = 'g' + n;
      li.append(Elements.icon(i.kind), el('b', '', i.name), el('small', '', i.pkg || 'the8dungeon'));
      li.onclick = () => pick(n);
      return li;
    }));
    if (!found.length) $('glist').append(el('li', 'nothing', 'Nothing found'));
    aim(0);
  }
  function aim(n) {
    at = Math.max(0, Math.min(found.length - 1, n));
    [...$('glist').children].forEach((li, i) => li.setAttribute('aria-selected', i === at && !!found.length));
    $('glist').children[at]?.scrollIntoView({ block: 'nearest' });
    $('gtext').setAttribute('aria-activedescendant', found.length ? 'g' + at : '');
  }
  function pick(n) {
    $('goto').close();
    if (found[n]) Workspace.open(found[n]);
  }
  function openSearch() {
    if (document.querySelector('dialog[open]')) return;
    window.Blockly?.hideChaff();
    $('gtext').value = '';
    $('goto').showModal();
    search();
  }

  // ---- set up ----

  // A border that is dragged, or moved with the arrow keys.
  function border(id, vertical, set) {
    const b = $(id);
    b.onpointerdown = (e) => {
      b.setPointerCapture(e.pointerId);
      b.onpointermove = (m) => set(vertical ? innerHeight - m.clientY - 30 : m.clientX - 44);
    };
    b.onpointerup = b.onpointercancel = () => { b.onpointermove = null; keep(); };
    b.onkeydown = (e) => {
      const d = { ArrowUp: 20, ArrowRight: 20, ArrowDown: -20, ArrowLeft: -20 }[e.key];
      if (!d) return;
      e.preventDefault();
      set((vertical ? view.high : view.wide) + d);
      keep();
    };
  }
  function sizes() {
    view.wide = Math.max(170, Math.min(innerWidth * 0.45, view.wide));
    view.high = Math.max(90, Math.min(innerHeight * 0.6, view.high));
    document.body.style.setProperty('--wide', view.wide + 'px');
    document.body.style.setProperty('--high', view.high + 'px');
  }

  function place() {
    dress();
    $('look').textContent = 'IDEA window: ' + (view.plain ? 'off' : 'on');
    $('look').hidden = inIde || small.matches;
    // Three views and the repo buttons live where the look needs them.
    for (const id of ['links', 'problems', 'todo']) (on ? $('win') : $('side')).append($(id));
    if (!on) $('side').append($('editor'));
    if (on) $('tool').append($('stool'));
    else $('space').prepend($('stool'));
    if (!on) $('stool').hidden = false;
    if (on) { showWindow(''); Workspace.showView('code'); $('side').dataset.view = 'code'; showTool(view.tool); }
    Workspace.layout();
  }

  function start() {
    for (const b of document.querySelectorAll('#stripe [data-tool]')) {
      b.onclick = () => showTool(view.tool === b.dataset.tool ? '' : b.dataset.tool);
    }
    for (const b of document.querySelectorAll('#stripe [data-win]')) {
      b.onclick = () => showWindow(win === b.dataset.win ? '' : b.dataset.win);
    }
    const blocks = () => {
      $('sblocks').setAttribute('aria-pressed', view.blocks);
      document.body.classList.toggle('noblocks', on && !view.blocks);
      Workspace.layout();
    };
    $('sblocks').onclick = () => { view.blocks = !view.blocks; keep(); blocks(); };
    $('winhide').onclick = () => showWindow('');
    $('toolhide').onclick = () => showTool('');
    $('toolnew').onclick = () => $('new').click();
    $('changeout').onclick = () => (window.Project?.linked ? Project.saveAll() : $('export').click());
    $('mark').onclick = () => showWindow(win === 'problems' ? '' : 'problems');
    $('everywhere').onclick = openSearch;
    $('look').onclick = () => { view.plain = !view.plain; keep(); $('morem').hidePopover(); place(); };
    $('gtext').oninput = search;
    $('gtext').onkeydown = (e) => {
      const d = { ArrowDown: 1, ArrowUp: -1 }[e.key];
      if (d) { e.preventDefault(); aim(at + d); } else if (e.key === 'Enter') { e.preventDefault(); pick(at); }
    };
    $('goto').onclick = (e) => { if (e.target === $('goto')) $('goto').close(); };
    // Shift alone, twice within half a second.
    let shift = 0;
    let alone = false;
    addEventListener('keydown', (e) => { alone = e.key === 'Shift' && !e.repeat && !e.ctrlKey && !e.altKey; if (!alone) shift = 0; }, true);
    addEventListener('pointerdown', () => { alone = false; shift = 0; }, true);
    addEventListener('keyup', (e) => {
      if (!on || e.key !== 'Shift' || !alone) return;
      if (e.timeStamp - shift < 500) { shift = 0; openSearch(); } else shift = e.timeStamp;
    }, true);

    border('tooledge', false, (n) => { view.wide = n; sizes(); });
    border('winedge', true, (n) => { view.high = n; sizes(); });
    sizes();
    $('code').addEventListener('scroll', () => { $('lines').scrollTop = $('code').scrollTop; });
    $('code').addEventListener('click', clicked);
    new MutationObserver(renderMark).observe($('nprob'), { childList: true, attributes: true });
    renderMark();
    Workspace.onSelect((id, named) => {
      if (!on) return;
      member = named;
      const part = Workspace.partsOf(id)[0];
      if (part) placeCaret(part[0]);
      render();
    });
    small.addEventListener('change', place);
    blocks();
    place();
  }

  window.Idea = { start, render, show, get on() { return on; } };
}

/*
 * The Workspace tab: every class of the mod as a tile, laid out like
 * MCreator's workspace (folders = packages, search, type filter, sort).
 * It only draws and asks; workspace.js opens, copies and removes classes.
 *
 * An element: { key, name, kind, pkg, title, state } where pkg is the
 * package inside the mod ('' = its root) and state is 'draft' (new),
 * 'changed', 'open' or ''.
 */
{
  const $ = (id) => document.getElementById(id);
  const STORE = 'the8dungeon-blockly-space';
  const ROOT = 'the8dungeon';
  // Kind -> icon (24 x 24 path) and colour, in the order of the filter row.
  const KINDS = {
    Event: ['M13.500 2.500 5 13.500h5.500L9.500 21.500 19 10h-6z', '#6897bb'],
    Registry: ['M4 4.500h4v4H4zM10.500 5h10v3h-10zM4 10h4v4H4zM10.500 10.500h10v3h-10zM4 15.500h4v4H4zM10.500 16h10v3h-10z', '#e8bf6a'],
    Packet: ['M3 6.500h11V3l6.500 5-6.500 5V9.500H3zM21 14.500H10V11l-6.500 5 6.500 5v-3.500h11z', '#4ea6a6'],
    Mixin: ['M10 3.500a2.500 2.500 0 0 1 4.700 1.500H20v5.300a2.500 2.500 0 1 0 0 4.400V20H5v-4.800a2.500 2.500 0 1 1 0-4.900V5h5.200z', '#cc7832'],
    Screen: ['M3 4h18v16H3zM5.500 9v8.500h13V9z', '#a98bbd'],
    Entity: ['M4 4h16v16H4zM7 8v3.500h3.500V8zM13.500 8v3.500H17V8zM10.500 11.500V13H8.500v4.500h2V16h3v1.500h2V13h-2v-1.500z', '#7cab68'],
    'Saved data': ['M12 3c4.500 0 8 1.200 8 2.900S16.500 8.800 12 8.800 4 7.600 4 5.900 7.500 3 12 3zM4 8.600c1.600 1.300 4.600 2 8 2s6.400-.700 8-2V13c0 1.700-3.500 2.900-8 2.900S4 14.700 4 13zM4 15.700c1.600 1.300 4.600 2 8 2s6.400-.700 8-2v2.400c0 1.700-3.500 2.900-8 2.900s-8-1.200-8-2.900z', '#c08a6a'],
    GameTest: ['M9 3h6v2h-1v4.500l5.500 9.300A1.500 1.500 0 0 1 18.200 21H5.800a1.500 1.500 0 0 1-1.300-2.200L10 9.500V5H9zM9.600 14h4.800L12.200 10h-.4z', '#8f9d8f'],
    Class: ['M12 3a9 9 0 0 1 6.900 3.200L16.200 8.500A5.500 5.500 0 1 0 16.200 15.500L18.900 17.800A9 9 0 1 1 12 3z', '#8d9199'],
  };
  const STATES = { draft: 'New', changed: 'Changed', open: 'Open', '': '' };

  let actions = {};
  let view = { folder: '', sort: 'name', look: 'tiles' };
  try { view = { ...view, ...JSON.parse(localStorage.getItem(STORE)) }; }
  catch (e) {}
  const picked = new Set(); // kinds to show; empty = all

  const el = (tag, cls, text) => {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  };
  const svg = (path) => '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill-rule="evenodd" d="' + path + '"/></svg>';
  const FOLDER = svg('M3 5h6.500l2 2.500H21V19H3z');
  const FOLDER_OPEN = svg('M3 5h6.500l2 2.500H19V10H7l-4 7.500zM7.800 11.500H22.500L19 19H4z');
  function icon(kind) {
    const [path, colour] = KINDS[kind] || KINDS.Class;
    const i = el('i');
    i.innerHTML = svg(path);
    i.style.background = colour;
    i.setAttribute('aria-hidden', 'true');
    return i;
  }
  const within = (pkg, folder) =>
    !folder || pkg === folder || pkg.startsWith(folder + '.');

  function go(change) {
    view = { ...view, ...change };
    try { localStorage.setItem(STORE, JSON.stringify(view)); } catch (e) {}
    if ('folder' in change) $('sfind').value = ''; // leaves the search
    render();
    if ('folder' in change) $('slist').scrollTop = $('space').scrollTop = 0;
  }

  // ---- parts ----

  // Packages with something new or changed in them -> 'draft' or 'changed'.
  let marks = new Map();
  function markFolders(items) {
    marks = new Map();
    for (const { pkg, state } of items) {
      if (state !== 'draft' && state !== 'changed') continue;
      const parts = pkg ? pkg.split('.') : [];
      for (let n = 0; n <= parts.length; n++) {
        const f = parts.slice(0, n).join('.');
        if (marks.get(f) !== 'changed') marks.set(f, state);
      }
    }
  }

  // Every package and its parents -> number of classes below it.
  function folders(items) {
    const count = new Map();
    for (const { pkg } of items) {
      const parts = pkg ? pkg.split('.') : [];
      for (let n = 1; n <= parts.length; n++) {
        const f = parts.slice(0, n).join('.');
        count.set(f, (count.get(f) || 0) + 1);
      }
    }
    return new Map([...count].sort(([a], [b]) => a.localeCompare(b)));
  }

  // Packages, and the classes of the open one.
  function renderTree(all, items) {
    const tree = $('stree');
    const top = tree.scrollTop;
    tree.replaceChildren();
    const line = (depth, sign, name, state) => {
      const b = el('button', state || '');
      b.style.paddingInlineStart = 6 + depth * 14 + 'px';
      b.append(sign, el('span', '', name));
      const li = el('li');
      li.append(b);
      tree.append(li);
      return b;
    };
    const row = (folder, name, n, depth) => {
      const sign = el('i', 'dir');
      sign.innerHTML = within(view.folder, folder) ? FOLDER_OPEN : FOLDER;
      const b = line(depth, sign, name, marks.get(folder));
      b.append(el('em', '', n));
      b.setAttribute('aria-current', folder === view.folder);
      b.onclick = () => go({ folder });
      if (folder === view.folder) here = tree.children.length;
    };
    let here = 0; // the classes go after the packages of the open one
    row('', ROOT, items.length, 0);
    for (const [f, n] of all) {
      const depth = f.split('.').length;
      // Closed branches stay closed: only the way to the open folder shows.
      const parent = f.slice(0, Math.max(0, f.lastIndexOf('.')));
      if (depth === 1 || within(view.folder, parent)) {
        row(f, f.split('.').pop(), n, depth);
        if (parent === view.folder) here = tree.children.length;
      }
    }
    const after = tree.children[here] || null;
    const depth = view.folder ? view.folder.split('.').length : 0;
    for (const i of items.filter((x) => x.pkg === view.folder).sort(SORT.name)) {
      const b = line(depth + 1, icon(i.kind), i.name, i.state);
      b.title = i.title + (i.state === 'draft' ? '\nNew' : i.state === 'changed' ? '\nChanged' : '');
      b.onclick = () => actions.open(i);
      b.oncontextmenu = (e) => { e.preventDefault(); menu(b, i); };
      tree.insertBefore(b.parentNode, after);
    }
    tree.scrollTop = top;
  }

  function renderCrumbs(searching) {
    const nav = $('scrumbs');
    nav.replaceChildren();
    const parts = searching ? ['search results']
      : view.folder ? view.folder.split('.') : [];
    [ROOT, ...parts].forEach((name, i) => {
      if (i) nav.append(el('span', '', '›'));
      const last = i === parts.length;
      const b = el('button', '', name);
      if (last) b.setAttribute('aria-current', 'true');
      if (!searching || !last) {
        b.onclick = () => go({ folder: parts.slice(0, i).join('.') });
      }
      nav.append(b);
    });
  }

  function renderKinds(items) {
    const row = $('skinds');
    row.replaceChildren();
    for (const [kind, [, colour]] of Object.entries(KINDS)) {
      const n = items.filter((i) => i.kind === kind).length;
      if (!n && !picked.has(kind)) continue;
      const b = el('button', '', kind + ' ' + n);
      b.style.setProperty('--c', colour);
      b.setAttribute('aria-pressed', picked.has(kind));
      b.onclick = () => {
        if (!picked.delete(kind)) picked.add(kind);
        render();
      };
      row.append(b);
    }
  }

  function tile(item, showPkg) {
    const li = el('li', 'tile' + (/^(draft|changed)$/.test(item.state) ? ' ' + item.state : ''));
    const b = el('button', 'open');
    const where = showPkg ? (item.pkg || ROOT) + ' · ' : '';
    b.append(icon(item.kind), el('b', '', item.name),
      el('small', '', where + item.kind));
    if (item.state) b.append(el('span', 'state ' + item.state, STATES[item.state]));
    b.title = item.title;
    b.onclick = () => actions.open(item);
    const more = el('button', 'more', '⋯');
    more.setAttribute('aria-label', 'More for ' + item.name);
    more.setAttribute('aria-haspopup', 'menu');
    more.onclick = () => menu(more, item);
    li.append(b, more);
    li.oncontextmenu = (e) => { e.preventDefault(); menu(more, item); };
    return li;
  }

  function folderTile(folder, n) {
    const li = el('li', 'tile folder ' + (marks.get(folder) || ''));
    const b = el('button', 'open');
    const sign = el('i', 'dir');
    sign.innerHTML = FOLDER;
    b.append(sign, el('b', '', folder.split('.').pop()),
      el('small', '', n + (n === 1 ? ' class' : ' classes')));
    b.onclick = () => go({ folder });
    li.append(b);
    return li;
  }

  // ---- menu of one class ----

  function menu(button, item) {
    const m = $('smenu');
    m.replaceChildren();
    for (const [label, run] of actions.menu(item)) {
      const b = el('button', '', label);
      b.setAttribute('role', 'menuitem');
      b.onclick = () => { m.hidePopover(); run(); };
      m.append(b);
    }
    m.showPopover();
    const r = button.getBoundingClientRect();
    m.style.left = Math.max(4, Math.min(r.right - m.offsetWidth,
      innerWidth - m.offsetWidth - 4)) + 'px';
    m.style.top = Math.max(4, Math.min(r.bottom + 2,
      innerHeight - m.offsetHeight - 4)) + 'px';
    m.firstChild?.focus();
  }

  function menuKeys(e) {
    const step = { ArrowDown: 1, ArrowUp: -1 }[e.key];
    if (!step) return;
    e.preventDefault();
    const list = [...$('smenu').children];
    const at = list.indexOf(document.activeElement);
    list[(at + step + list.length) % list.length].focus();
  }

  // ---- all of it ----

  const SORT = {
    name: (a, b) => a.name.localeCompare(b.name),
    kind: (a, b) => Object.keys(KINDS).indexOf(a.kind) -
      Object.keys(KINDS).indexOf(b.kind) || SORT.name(a, b),
    state: (a, b) => {
      const order = ['changed', 'draft', 'open', ''];
      return order.indexOf(a.state) - order.indexOf(b.state) || SORT.name(a, b);
    },
  };

  let shown = [];
  function render() {
    const items = actions.items();
    const all = folders(items);
    if (view.folder && !all.has(view.folder)) view.folder = '';
    const want = $('sfind').value.trim().toLowerCase();
    // A search looks in the whole mod, a type filter below the folder.
    const scope = items.filter((i) => (want
      ? (i.name + ' ' + i.title).toLowerCase().includes(want)
      : within(i.pkg, view.folder)));
    const flat = !!want || picked.size > 0;
    shown = scope.filter((i) => (!picked.size || picked.has(i.kind)) &&
      (flat || i.pkg === view.folder)).sort(SORT[view.sort] || SORT.name);

    markFolders(items);
    renderTree(all, items);
    renderCrumbs(!!want);
    renderKinds(scope);
    const grid = $('sgrid');
    grid.className = view.look;
    grid.replaceChildren();
    if (!flat) {
      for (const [f, n] of all) {
        if (f.slice(0, Math.max(0, f.lastIndexOf('.'))) === view.folder) {
          grid.append(folderTile(f, n));
        }
      }
    }
    for (const i of shown) grid.append(tile(i, flat));
    $('sempty').textContent = grid.children.length ? ''
      : !items.length ? 'No classes yet. Make one with New element, or link the ' +
        'mod with Open folder.'
        : 'No class matches. Clear the search or the type filter.';
    $('sfind').placeholder = 'Search ' + items.length + ' classes or an event';
    $('ssort').value = view.sort;
    $('slook').value = view.look;
  }

  function init(handlers) {
    actions = handlers;
    $('sfind').oninput = render;
    $('sfind').onkeydown = (e) => {
      if (e.key === 'Enter' && shown[0]) actions.open(shown[0]);
    };
    $('ssort').onchange = () => go({ sort: $('ssort').value });
    $('slook').onchange = () => go({ look: $('slook').value });
    $('smenu').onkeydown = menuKeys;
  }

  window.Elements = { KINDS, icon, init, menu, render, get folder() { return view.folder; } };
}

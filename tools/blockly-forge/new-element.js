/*
 * The New element dialog: pick a kind, then its name and package. Also the
 * "To finish" list above the code of a class made here.
 */
{
  const $ = (id) => document.getElementById(id);
  const { KINDS, MOD } = Templates;
  let actions = {};
  let kind = null;
  let own = false; // the name was typed, no longer follows the fields

  const el = (tag, cls, text) => {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  };

  // ---- step 1: the kinds ----

  function showKinds() {
    $('ntitle').textContent = 'New element';
    $('nform').hidden = true;
    $('nkinds').hidden = false;
    if (kind) $('nkinds').querySelector('[data-kind="' + kind + '"]').focus();
  }

  function renderKinds() {
    for (const [id, k] of Object.entries(KINDS)) {
      const li = el('li', 'tile');
      const b = el('button', 'open');
      b.append(Elements.icon(id), el('b', '', k.label), el('small', '', k.hint));
      b.dataset.kind = id;
      b.onclick = () => showForm(id);
      li.append(b);
      $('nkinds').append(li);
    }
  }

  // ---- step 2: name and package ----

  const extra = () => Object.fromEntries((KINDS[kind].fields || [])
    .map(([id]) => [id, $('nx-' + id).value]));

  // The open folder where it suits the kind, else the kind's own package.
  function packageFor(k) {
    const folder = Elements.folder;
    const inside = folder === k.pkg || folder.startsWith(k.pkg + '.');
    const use = folder && folder !== actions.outside && (k.anywhere || inside)
      ? folder : k.pkg;
    return use ? MOD + '.' + use : MOD;
  }

  function showForm(id) {
    kind = id;
    own = false;
    const k = KINDS[id];
    $('ntitle').textContent = 'New ' + (k.label === 'GameTest' ? k.label : k.label.toLowerCase());
    $('nextra').replaceChildren();
    for (const [name, label, value] of k.fields || []) {
      const box = el('label', '', label);
      const input = el(typeof value === 'string' ? 'input' : 'select');
      input.id = 'nx-' + name;
      if (typeof value === 'string') {
        input.value = value;
        input.spellcheck = false;
        input.autocomplete = input.autocapitalize = 'off';
      } else {
        for (const [v, text] of Object.entries(value)) input.append(new Option(text, v));
      }
      input.oninput = () => {
        if (!own) $('nname').value = k.name(extra());
        check();
      };
      box.append(input);
      $('nextra').append(box);
    }
    $('npkg').value = packageFor(k);
    $('npkgs').replaceChildren(...actions.packages().map((p) => new Option(p, p)));
    $('nname').value = k.name(extra());
    $('nkinds').hidden = true;
    $('nform').hidden = false;
    check();
    $('nname').focus();
    $('nname').select();
  }

  // Shows what is wrong; true when the class can be made.
  function check() {
    const k = KINDS[kind];
    const name = $('nname').value.trim();
    const pkg = $('npkg').value.trim();
    const problem =
      !/^[A-Z]\w*$/.test(name) ? 'The class name starts with a capital letter and has only letters, digits or _'
      : k.rule && !k.rule[0].test(name) ? k.rule[1]
      : !/^[a-z_]\w*(\.[a-z_]\w*)*$/.test(pkg) ? 'The package is lower case words with dots between'
      : k.fixed && !(pkg + '.').startsWith(MOD + '.' + k.pkg + '.') ? 'This kind only works in ' + MOD + '.' + k.pkg
      : k.check?.(extra()) || (actions.taken(name, pkg) ? name + ' already exists in this package' : '');
    $('nmsg').textContent = problem;
    $('nok').disabled = !!problem;
    return !problem;
  }

  function create() {
    if (!check()) return;
    const name = $('nname').value.trim();
    const pkg = $('npkg').value.trim();
    const o = extra();
    $('nnew').close();
    const text = KINDS[kind].text;
    justMade = KINDS[kind].steps(name, pkg, o).length > 0;
    actions.create({ kind, extra: o }, name, pkg, text && text(name, pkg, o));
  }

  // ---- what is left to do in other files ----

  // made: { kind, extra } kept with the draft; follows a rename. An entity
  // of the repo is checked the same way.
  let justMade = false; // show the list once, right after creating
  let ask = 0; // only the newest question may draw
  async function renderSteps(made, name, pkg) {
    const mine = ++ask;
    const box = $('todo');
    const k = made && KINDS[made.kind];
    const id = pkg + '.' + name;
    if (box.dataset.id !== id) {
      box.dataset.id = id;
      box.dataset.key = $('todomsg').textContent = '';
    }
    if (!k || !k.steps(name, pkg, made.extra).length) {
      box.hidden = true;
      actions.count(null);
      return;
    }
    const texts = {};
    for (const n of k.needs || []) {
      const path = actions.repoPath(n);
      if (path) texts[n] = await actions.text(path).catch(() => undefined);
    }
    if (mine !== ask) return;
    const steps = k.steps(name, pkg, made.extra, texts)
      .map((s) => ({ ...s, ready: !!s.done?.(texts, actions.lang()) }));
    const key = JSON.stringify(steps);
    box.hidden = false;
    if (box.dataset.key === key) return; // keep the scroll and focus
    box.dataset.key = key;
    draw(steps);
    if (justMade) { justMade = false; if (steps.some((s) => !s.ready)) actions.showSteps(); }
  }

  function draw(steps) {
    const left = steps.filter((s) => !s.ready);
    actions.count(left.length);
    $('todosum').textContent = left.length
      ? left.length + (left.length === 1 ? ' change' : ' changes') + ' left in other files'
      : 'Registered: nothing left to do in other files';
    const auto = left.filter((s) => s.place && actions.repoPath(s.file.slice(0, -5)));
    $('todoall').hidden = !auto.length;
    $('todoall').textContent = 'Register for me (' + auto.length + ')';
    $('todoall').onclick = () => register(auto);
    $('todolist').replaceChildren(...steps.map(({ file, code, note, imports, ready }) => {
      const li = el('li', ready ? 'ready' : '');
      const head = el('div');
      const cls = /^\w+\.java$/.test(file) && actions.repoPath(file.slice(0, -5));
      if (cls) {
        const go = el('button', 'link', file);
        go.title = 'Open ' + cls;
        go.onclick = () => actions.openPath(cls);
        head.append(go);
      } else head.append(el('span', '', file));
      li.append(head);
      if (ready) {
        head.append(el('span', 'tick', '✓ Done'));
        return li;
      }
      const copy = el('button', 'ghost', 'Copy');
      copy.setAttribute('aria-label', 'Copy for ' + file);
      copy.onclick = () => actions.copy(copy, code);
      head.append(copy);
      if (note) li.append(el('p', '', note + (imports ? ' Import ' + imports.join(', ') + '.' : '')));
      li.append(el('code', '', code));
      return li;
    }));
  }

  // Writes the steps into the registry classes, as changes on this page.
  async function register(steps) {
    $('todoall').disabled = true;
    const missed = [];
    const files = [...new Set(steps.map((s) => s.file))];
    try {
      for (const file of files) {
        await actions.change(actions.repoPath(file.slice(0, -5)), (text) => {
          for (const s of steps.filter((x) => x.file === file)) {
            const next = Templates.insert(text, s);
            if (next === null) missed.push(file); else text = next;
          }
          return text;
        });
      }
      $('todomsg').textContent = missed.length
        ? 'No place found in ' + [...new Set(missed)].join(', ') + ': add that part by hand.'
        : 'Added to ' + files.join(' and ') + (files.length > 1
          ? '. Both are open as changed classes: copy them into the repo with this one.'
          : '. It is open as a changed class: copy it into the repo with this one.');
    } catch (e) {
      $('todomsg').textContent = 'Could not register: ' + e.message;
    } finally { $('todoall').disabled = false; }
    actions.refresh();
  }

  function init(handlers) {
    actions = handlers;
    renderKinds();
    $('new').onclick = () => { kind = null; showKinds(); $('nnew').showModal(); };
    $('nback').onclick = showKinds;
    $('nclose').onclick = () => $('nnew').close();
    $('nname').oninput = () => { own = true; check(); };
    $('npkg').oninput = check;
    $('nform').onsubmit = (e) => { e.preventDefault(); create(); };
  }

  window.NewElement = { init, renderSteps };
}

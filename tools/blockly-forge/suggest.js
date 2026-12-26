/*
 * Suggestions while typing in a block's text field, like in IntelliJ: opens
 * on typing or Ctrl+Space, Enter or Tab puts the choice in, Esc closes it.
 * What to offer comes from java-complete.js. A class that is not imported yet
 * is noted on the block, whose code then brings the import along.
 */
{
  // Fields that hold Java, by name; the others get no list.
  const MODES = { CODE: 'code', LEFT: 'code', VALUES: 'code', PARAMS: 'type', MODS: 'mods', HEAD: 'head',
    ANN: 'ann', IMPORTS: 'import' };
  const LETTER = { c: 'C', r: 'R', i: 'I', e: 'E', a: '@', m: 'm', f: 'f', v: 'v', t: 'T', p: 'p', k: '' };
  let ws = null;
  let page = null; // { code(), path(), drafts() }
  let engine = null;
  let loading = null;
  let field = null; // being edited
  let input = null;
  let place = null; // { text, start, mode, path }: around the field
  let shown = []; // items of the open list
  let at = 0; // the chosen one
  let from = 0; // where the typed word starts
  let box = null;

  const modeOf = (f) => {
    const type = f.getSourceBlock()?.type || '';
    if (/^java_/.test(type)) return /^T\d+$/.test(f.name) ? 'code' : MODES[f.name];
    if (/^java_code/.test(type) || (type === 'java_code_get')) return 'code';
    if (/^(forge_send_message|cmd_reply)$/.test(type) && f.name === 'TEXT' &&
      f.getSourceBlock().getFieldValue('MODE') === 'KEY') return 'key';
    return undefined;
  };

  // The class list is large: its script is async and read on first use.
  function load() {
    loading ??= new Promise((done) => {
      if (window.JAVA_API || document.readyState === 'complete') done();
      else addEventListener('load', done, { once: true });
    }).then(() => {
      engine = JavaComplete.create(window.JAVA_API || '');
      window.JAVA_API = null;
    });
    return loading.then(async () => {
      const now = { ...await RepoLink.allSources(), ...await page.drafts() };
      const own = page.path();
      for (const [path, text] of Object.entries(now)) if (path.endsWith('.java') && path !== own) engine.setSource(path, text);
      // A tab that was closed or renamed.
      for (const path of [...engine.files.keys()]) if (path !== own && !(path in now)) engine.setSource(path, null);
      return now;
    });
  }

  // Where the field stands in the generated class.
  function locate(f) {
    const mode = modeOf(f);
    const block = f.getSourceBlock();
    const code = page.code();
    const mark = (s) => { const i = code.indexOf(s); return i < 0 ? -1 : i + s.length; };
    let i = mark('\u0004' + block.id + ':' + f.name + '\u0005');
    // An empty field prints nothing: the nearest block around it does.
    for (let b = block; i < 0 && b; b = b.getParent()) i = mark('\u0001' + b.id + '\u0002');
    const label = block.src_?.t.find((x) => x.f === f.name)?.l;
    return { text: JavaBlocks.plain(code), start: i < 0 ? 0 : JavaBlocks.plain(code.slice(0, i)).length,
      path: page.path() || '(new)', loose: i < 0,
      mode: f.name === 'LEFT' && /^(var|field)$/.test(label) ? 'type' : mode };
  }

  function hide() {
    if (box) box.hidden = true;
    shown = [];
    input?.removeAttribute('aria-activedescendant');
    input?.setAttribute('aria-expanded', 'false');
  }

  function stop() {
    hide();
    field = input = place = null;
  }

  function begin(f, el) {
    if (input === el && field === f) return;
    stop();
    if (!modeOf(f)) return;
    field = f;
    input = el;
    place = locate(f);
    el.setAttribute('role', 'combobox');
    el.setAttribute('aria-autocomplete', 'list');
    el.setAttribute('aria-controls', 'suggest');
    el.setAttribute('aria-expanded', 'false');
    const early = load();
    early.then(() => { if (input === el && el.dataset.typed) suggest(); });
  }

  function keys(caret) {
    const typed = input.value.slice(0, caret).toLowerCase();
    const lang = RepoLink.index?.lang.en_us || {};
    const all = Array.isArray(lang) ? lang : Object.keys(lang);
    const items = all.filter((k) => k.toLowerCase().includes(typed) && k !== input.value).slice(0, 80)
      .sort((a, b) => a.toLowerCase().indexOf(typed) - b.toLowerCase().indexOf(typed) || (a < b ? -1 : 1));
    return { from: 0, items: items.map((k) => ({ n: k, kind: 'k', type: String(lang[k] ?? ''), text: k })) };
  }

  function suggest(asked) {
    if (!input || !place) return;
    const caret = input.selectionStart;
    if (caret !== input.selectionEnd) return hide();
    const before = input.value.slice(0, caret);
    let r;
    if (place.mode === 'key') r = keys(caret);
    else {
      if (!engine) return;
      // Nothing typed yet: only after a dot, or a type and a space.
      if (!asked && !/[\w$.]$|::$|[\w>\]] $/.test(before)) return hide();
      if (!asked && / $/.test(before) && !/(^|[\s(,<])([A-Z][\w.]*(<[^()]*>)?|int|float|double|boolean|long)(\[\])* $/.test(before)) return hide();
      r = engine.complete({ text: place.loose ? '' : place.text, start: place.start, path: place.path,
        input: input.value, caret, mode: place.mode });
    }
    // The word is there already.
    if (!asked && r.items.length === 1 && r.items[0].text === before.slice(r.from)) return hide();
    shown = r.items;
    from = r.from;
    at = 0;
    if (!shown.length) return hide();
    draw(before.slice(from));
  }

  // The letters of a name that were typed.
  function lit(b, name, word) {
    const low = name.toLowerCase();
    const w = word.toLowerCase();
    const whole = low.indexOf(w);
    let k = 0;
    for (let i = 0; i < name.length; i++) {
      const on = whole >= 0 ? i >= whole && i < whole + w.length : k < w.length && low[i] === w[k];
      if (on) k++;
      const last = b.lastChild;
      if (on === (last?.nodeName === 'U') && last) last.textContent += name[i];
      else if (on) b.append(Object.assign(document.createElement('u'), { textContent: name[i] }));
      else b.append(name[i]);
    }
  }

  function draw(word) {
    box.replaceChildren(...shown.map((item, i) => {
      const row = document.createElement('div');
      row.id = 'sug' + i;
      row.setAttribute('role', 'option');
      row.className = item.dep ? 'dep' : '';
      const icon = document.createElement('i');
      icon.className = item.kind;
      icon.textContent = LETTER[item.kind] ?? '';
      icon.ariaHidden = 'true';
      const name = document.createElement('b');
      lit(name, item.n, word);
      row.append(icon, name);
      const more = (item.sig || '') + (item.note ? ' (' + item.note + ')' : '');
      if (more) row.append(Object.assign(document.createElement('span'), { textContent: more.trim() }));
      if (item.type) row.append(Object.assign(document.createElement('small'), { textContent: item.type }));
      row.title = item.n + (item.sig || '') + (item.type ? ': ' + item.type : '') + (item.note ? '\n' + item.note : '') +
        (item.dep ? '\nDeprecated' : '');
      row.onclick = () => take(i);
      return row;
    }));
    // Inside a dialog only its own content is on top.
    const home = input.closest('dialog') || document.body;
    if (box.parentNode !== home) home.append(box);
    box.hidden = false;
    input.setAttribute('aria-expanded', 'true');
    settle();
    choose(0);
  }

  function settle() {
    if (!input || box.hidden) return;
    const line = input.getBoundingClientRect();
    // Below the buttons of a dialog, which stay in reach.
    const r = { left: line.left, top: line.top, bottom: (input.closest('dialog') || input).getBoundingClientRect().bottom };
    const view = window.visualViewport;
    const [top, bottom] = [view?.offsetTop || 0, (view?.offsetTop || 0) + (view?.height || innerHeight)];
    const below = bottom - r.bottom - 10;
    const above = r.top - top - 10;
    const up = below < 150 && above > below;
    const room = Math.max(76, Math.min(320, up ? above : below));
    box.style.maxHeight = room + 'px';
    box.style.top = (up ? r.top - 4 - Math.min(room, box.scrollHeight + 2) : r.bottom + 4) + 'px';
    box.style.left = Math.max(8, Math.min(r.left, innerWidth - box.offsetWidth - 8)) + 'px';
  }

  function choose(i) {
    at = (i + shown.length) % shown.length;
    [...box.children].forEach((row, k) => row.setAttribute('aria-selected', k === at));
    box.children[at].scrollIntoView({ block: 'nearest' });
    input.setAttribute('aria-activedescendant', 'sug' + at);
  }

  function take(i) {
    const item = shown[i];
    const el = input;
    const rest = el.value.slice(el.selectionStart);
    const tail = place.mode === 'import' && !/^\s*;/.test(rest) ? ';' : '';
    const text = item.text + tail;
    const spot = from + text.length - (item.back || 0);
    // The rest of the word goes too, as with Tab.
    const word = place.mode === 'key' ? rest : /^[\w$]*/.exec(rest)[0];
    if (item.imp) JavaBlocks.addImport(field.getSourceBlock(), item.imp);
    el.value = el.value.slice(0, from) + text + rest.slice(word.length);
    hide();
    el.focus();
    el.setSelectionRange(spot, spot);
    el.dispatchEvent(new InputEvent('input', { bubbles: true, data: null, inputType: 'insertReplacementText' }));
    el.setSelectionRange(spot, spot);
    hide();
  }

  function init(workspace, hooks) {
    ws = workspace;
    page = hooks;
    box = document.createElement('div');
    box.id = 'suggest';
    box.setAttribute('role', 'listbox');
    box.setAttribute('aria-label', 'Suggestions');
    box.hidden = true;
    document.body.append(box);
    // Keeps the caret in the field.
    box.addEventListener('pointerdown', (e) => e.stopPropagation());
    box.addEventListener('mousedown', (e) => e.preventDefault());

    // Which field an editor belongs to: in place, or the page's own prompt.
    const Field = Blockly.FieldTextInput.prototype;
    const open = Field.showEditor_;
    Field.showEditor_ = function (...args) {
      open.apply(this, args);
      const own = document.querySelector('.blocklyWidgetDiv .blocklyHtmlInput');
      const ask = document.getElementById('prompt').open ? document.getElementById('ptext') : null;
      if ((ask || own) && this.getSourceBlock()?.workspace === ws) begin(this, ask || own);
    };
    document.addEventListener('input', (e) => {
      if (e.target !== input || !input) return;
      input.dataset.typed = '1';
      if (e.inputType !== 'insertReplacementText' || e.data) suggest();
    });
    document.addEventListener('focusout', (e) => {
      if (e.target === input) setTimeout(() => { if (document.activeElement !== input) stop(); });
    });
    document.getElementById('prompt').addEventListener('close', stop);
    // Before Blockly, which would end the edit on Enter, Tab and Esc.
    window.addEventListener('keydown', (e) => {
      if (!input || e.target !== input || e.isComposing) return;
      const open = !box.hidden && shown.length > 0;
      const eat = () => { e.preventDefault(); e.stopImmediatePropagation(); };
      if (e.key === ' ' && (e.ctrlKey || e.metaKey)) { eat(); suggest(true); return; }
      if (!open) return;
      // The whole word was typed: Enter ends the edit.
      if (e.key === 'Enter' && at === 0 && shown[0].text === input.value.slice(from, input.selectionStart)) { hide(); return; }
      const page = Math.max(1, Math.floor(box.clientHeight / box.children[0].offsetHeight) - 1);
      const move = { ArrowDown: at + 1, ArrowUp: at - 1, PageDown: Math.min(at + page, shown.length - 1),
        PageUp: Math.max(at - page, 0) }[e.key];
      if (move !== undefined) { eat(); choose(move); } else if ((e.key === 'Enter' || e.key === 'Tab') && !e.shiftKey) { eat(); take(at); } else if (e.key === 'Escape') { eat(); hide(); } else if (/^(ArrowLeft|ArrowRight|Home|End)$/.test(e.key)) hide();
    }, true);
    addEventListener('resize', settle);
    window.visualViewport?.addEventListener('resize', settle);
  }

  // For problems.js: the engine with every other class, and their text.
  window.Suggest = { init, ready: async () => ({ sources: await load(), engine }) };
}

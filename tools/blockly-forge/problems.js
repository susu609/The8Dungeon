/*
 * Errors and warnings of the open class, like the Problems window of
 * IntelliJ. What is wrong comes from java-complete.js; this file finds the
 * block and field it is about, shows it there and offers the quick fixes.
 */
{
  const WAIT = 350; // ms without a change before the class is checked
  const RANK = { error: 0, warning: 1, weak: 2 };
  const NAMES = { error: 'error', warning: 'warning', weak: 'weak warning' };
  const $ = (id) => document.getElementById(id);
  let ws = null;
  let page = null; // { code(), path(), drafts(), mark(list), show(block, at), changed() }
  let events = null; // simple names of the Forge events
  let list = []; // of the checked class, with the place of each
  let notes = []; // what the page itself has to say
  let checked = null; // { path, text } the list is about
  let timer = 0;
  let turn = 0;

  // Text without markers, and for each block and field where it stands.
  function layout(code) {
    const spans = [];
    const open = [];
    let text = '';
    for (const part of code.split(/(\u0001[^\u0002]*\u0002|\u0003|\u0004[^\u0005]*\u0005|\u0006)/)) {
      if (part[0] === '\u0001') open.push({ block: part.slice(1, -1), from: text.length });
      else if (part[0] === '\u0004') {
        const at = part.lastIndexOf(':');
        open.push({ block: part.slice(1, at), field: part.slice(at + 1, -1), from: text.length });
      } else if (part === '\u0003' || part === '\u0006') spans.push({ ...open.pop(), to: text.length });
      else text += part;
    }
    return { text, spans };
  }

  // The smallest block, and its field, around a problem.
  function locate(p, spans) {
    const around = spans.filter((s) => s.from <= p.a && s.to >= p.b)
      .sort((x, y) => (x.to - x.from) - (y.to - y.from) || (y.field ? 1 : 0) - (x.field ? 1 : 0));
    const field = around[0]?.field ? around[0] : null;
    return { block: around[0]?.block, field: field?.field, start: field?.from };
  }

  function check({ sources, engine }, path, text) {
    const others = Object.entries(sources).filter(([p]) => p !== path && p.endsWith('.java'));
    events ??= new Set(Object.values(ForgeBlocks.EVENTS).map((e) => e.type));
    return engine.check(path, text, { events, said: (re) => others.some(([, t]) => re.test(t)) })
      .map((p) => ({ ...p, line: text.slice(0, p.a).split('\n').length, word: text.slice(p.a, p.b) }));
  }

  const later = () => { clearTimeout(timer); timer = setTimeout(run, WAIT); };

  async function run() {
    const mine = ++turn;
    const code = page.code();
    if (!code) { checked = null; list = []; return draw(); }
    let ready;
    try { ready = await Suggest.ready(); } catch (e) { return; }
    if (mine !== turn) return;
    const { text, spans } = layout(code);
    const path = page.path() || '(new)';
    list = check(ready, path, text).map((p) => ({ ...p, ...locate(p, spans) }))
      .sort((x, y) => RANK[x.level] - RANK[y.level] || x.a - y.a);
    checked = { path, text };
    draw();
  }

  // ---- quick fixes ----

  const up = (block, type) => { while (block && block.type !== type) block = block.getSurroundParent(); return block; };

  function setWord(p, text, word = p.word) {
    const block = ws.getBlockById(p.block);
    const value = block.getFieldValue(p.field);
    // The field shows several lines as one: count the same words before it.
    let at = value.indexOf(word);
    for (let n = checked.text.slice(p.start, p.a).split(word).length; n > 1 && at >= 0; n--) at = value.indexOf(word, at + 1);
    if (at < 0) return;
    // A removed import takes its line along.
    const end = at + word.length + (text ? 0 : /^\s*\n?/.exec(value.slice(at + word.length))[0].length);
    block.setFieldValue(value.slice(0, at) + text + value.slice(end), p.field);
  }

  function addNote(p) {
    const { ann, on, imports } = p.fix;
    const holder = up(ws.getBlockById(p.block), on === 'class' ? 'java_class' : 'java_member');
    const note = Blockly.serialization.blocks.append({ type: 'java_ann', fields: { ANN: ann },
      extraState: { k: 'ann', t: ['@', { f: 'ANN', l: '@' }] },
      data: JSON.stringify({ imports: imports || [] }) }, ws, { recordUndo: true });
    const slot = holder.getInput('ANN')?.connection;
    // Without a slot: above the member, which then makes one.
    const place = slot || holder.previousConnection.targetConnection || null;
    const last = slot && slot.targetBlock();
    if (place && !last) place.connect(note.previousConnection);
    else if (last) {
      let b = last;
      while (b.getNextBlock()) b = b.getNextBlock();
      b.nextConnection.connect(note.previousConnection);
    } else note.nextConnection.connect(holder.previousConnection);
  }

  // -> [[label, action]]; none when the block has no place for it.
  function fixesOf(p) {
    const f = p.fix;
    const block = p.block && ws.getBlockById(p.block);
    if (!f || !block) return [];
    if (f.ann) {
      const holder = up(block, f.on === 'class' ? 'java_class' : 'java_member');
      return holder && (holder.getInput('ANN') || f.on === 'member') ? [['Add @' + f.ann.replace(/\(.*/, ''), () => addNote(p)]] : [];
    }
    if (f.imports) {
      return /^java_/.test(block.type) ? f.imports.map((name) => ['Import ' + name, () => JavaBlocks.addImport(block, name)]) : [];
    }
    if (f.static) {
      const member = up(block, 'java_member');
      const mods = member?.getFieldValue('MODS');
      if (typeof mods !== 'string') return [];
      return [['Make it static', () => member.setFieldValue(
        /^(public|protected|private)\b/.test(mods) ? mods.replace(/^\w+/, '$& static') : ('static ' + mods).trim(), 'MODS')]];
    }
    if (!p.field) return [];
    if (f.drop) return [['Remove it', () => setWord(p, '')]];
    return [['Change to ' + f.to, () => setWord(p, f.to, f.from)]];
  }

  function apply(action) {
    const group = Blockly.Events.getGroup();
    Blockly.Events.setGroup(true);
    try { action(); } finally { Blockly.Events.setGroup(group); }
    page.changed();
  }

  // ---- showing ----

  function draw() {
    const count = (level) => list.filter((p) => p.level === level).length + (level === 'warning' ? notes.length : 0);
    const [errors, warnings, weak] = [count('error'), count('warning'), count('weak')];
    const say = (n, level) => n + ' ' + NAMES[level] + (n === 1 ? '' : 's');
    const badge = $('nprob');
    badge.textContent = errors || warnings || weak || '✓';
    badge.className = errors ? 'error' : warnings ? 'warning' : weak ? 'weak' : '';
    const total = [[errors, 'error'], [warnings, 'warning'], [weak, 'weak']].filter(([n]) => n).map(([n, l]) => say(n, l)).join(', ');
    badge.title = total || 'No problems found';
    $('probsum').textContent = !checked ? (notes.length ? total : 'No class to check') : total || 'No problems found';
    $('problist').replaceChildren(...notes.map((text) => row({ level: 'warning', text })), ...list.map(row));
    outline();
    page.mark(checked ? list : []);
    page.count({ errors, path: checked?.path });
  }

  function row(p) {
    const li = document.createElement('li');
    li.className = p.level;
    const go = document.createElement(p.block ? 'button' : 'div');
    go.className = 'say';
    go.append(Object.assign(document.createElement('i'), { textContent: p.level === 'error' ? '!' : '▲', ariaHidden: 'true' }), p.text);
    if (p.line) go.append(' ', Object.assign(document.createElement('small'), { textContent: 'line ' + p.line }));
    go.title = NAMES[p.level];
    if (p.block) go.onclick = () => page.show(p.block, p.a);
    li.append(go);
    const fixes = fixesOf(p);
    if (fixes.length) {
      const box = document.createElement('div');
      box.append(...fixes.map(([label, action]) => {
        const b = Object.assign(document.createElement('button'), { className: 'ghost', textContent: label });
        b.onclick = () => apply(action);
        return b;
      }));
      li.append(box);
    }
    return li;
  }

  // Coloured edge and tooltip of the blocks with problems.
  function outline() {
    const by = new Map();
    for (const p of list) if (p.block) by.set(p.block, [...by.get(p.block) || [], p]);
    for (const b of ws.getAllBlocks(false)) {
      const mine = by.get(b.id) || [];
      const level = mine[0]?.level; // the list is sorted
      const root = b.getSvgRoot();
      root.classList.toggle('p-error', level === 'error');
      root.classList.toggle('p-warning', level === 'warning');
      if (mine.length) {
        if (b.plainTip_ === undefined) b.plainTip_ = b.tooltip;
        b.setTooltip(mine.map((p) => NAMES[p.level][0].toUpperCase() + NAMES[p.level].slice(1) + ': ' + p.text).join('\n'));
      } else if (b.plainTip_ !== undefined) {
        b.setTooltip(b.plainTip_);
        delete b.plainTip_;
      }
    }
  }

  function init(workspace, hooks) {
    ws = workspace;
    page = hooks;
  }

  window.Problems = {
    // The problems of any class, by its text.
    of: async (path, text) => check(await Suggest.ready(), path, text),
    init,
    // The class may have changed. said: the page's own messages.
    update(said) {
      notes = said;
      later();
    },
    // Problems still true for this text, to underline them.
    marks: (text) => (checked?.text === text ? list : []),
  };
}

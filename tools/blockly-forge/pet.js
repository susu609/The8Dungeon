/*
 * Clawd, the pet of the page: walks along the bottom of the blocks, naps when
 * nothing happens, and tells when the open class gets or loses an error.
 */
{
  const STORE = 'the8dungeon-blockly-pet';
  const NAP = 45000; // ms without anything to do
  const SPEED = 38; // px a second
  // One letter a pixel: b body, d its shade, e eye.
  const BODY = [
    '..bbbbbbbbbbbb..',
    '..bbbbbbbbbbbb..',
    '..bbebbbbbbebb..',
    'bbbbebbbbbbebbbb',
    'bbbbbbbbbbbbbbbb',
    '..bbbbbbbbbbbb..',
    '..dddddddddddd..',
  ];
  const LEGS = [3, 5, 10, 12];
  const COLOURS = { b: '#d97757', d: '#bd6244', e: '#1e1f22' };
  const $ = (id) => document.getElementById(id);
  const still = matchMedia('(prefers-reduced-motion:reduce)');
  let box = null;
  let on = true;
  let x = 0;
  let last = { errors: 0, path: null };
  let click = () => {}; // opens the Problems tab
  const timers = {};

  const after = (name, ms, run) => { clearTimeout(timers[name]); timers[name] = setTimeout(run, ms); };

  function draw() {
    const rect = (px, y, w, h, fill, cls) =>
      `<rect x="${px}" y="${y}" width="${w}" height="${h}" fill="${fill}"${cls ? ` class="${cls}"` : ''}/>`;
    let body = '';
    BODY.forEach((line, y) => {
      for (const m of line.matchAll(/b+|d+|e/g)) {
        if (m[0] === 'e') body += rect(m.index, y, 1, 1, COLOURS.b);
        else body += rect(m.index, y, m[0].length, 1, COLOURS[m[0][0]]);
      }
    });
    const eyes = [4, 11].map((px) => rect(px, 2, 1, 2, COLOURS.e, 'eye')).join('');
    const legs = LEGS.map((px, i) => rect(px, 7, 1, 2, COLOURS.d, 'leg' + (i % 2))).join('');
    return `<svg viewBox="0 0 16 9" shape-rendering="crispEdges" aria-hidden="true">${legs}<g class="body">${body}${eyes}</g></svg>`;
  }

  // Where it may walk: between the toolbox and the buttons at the right.
  function range() {
    const home = $('blocks').getBoundingClientRect();
    const tools = document.querySelector('.blocklyToolbox, .blocklyToolboxDiv')?.getBoundingClientRect();
    const from = (tools?.width ? tools.right - home.left : 0) + 12;
    return [from, Math.max(from, home.width - box.offsetWidth - 100)];
  }

  function place(to, seconds) {
    x = to;
    box.style.transitionDuration = seconds + 's';
    box.style.transform = `translateX(${Math.round(to)}px)`;
  }

  function mood(name) { box.dataset.mood = name; }

  function say(text, ms = 4000) {
    $('petsay').textContent = text;
    after('say', ms, () => { $('petsay').textContent = ''; });
  }

  function walk() {
    after('walk', 5000 + Math.random() * 9000, walk);
    if (!on || still.matches || document.hidden || !box.offsetWidth || box.dataset.mood !== 'calm') return;
    const [from, to] = range();
    const next = from + Math.random() * (to - from);
    const seconds = Math.abs(next - x) / SPEED;
    mood('walk');
    place(next, seconds);
    after('stop', seconds * 1000, () => mood('calm'));
  }

  // Something happened: awake for a while.
  function wake() {
    if (!box) return;
    if (box.dataset.mood === 'nap') mood('calm');
    after('nap', NAP, () => { clearTimeout(timers.stop); hold(); mood('nap'); });
  }

  // Stops where it is now.
  function hold() {
    const now = new DOMMatrix(getComputedStyle(box).transform).m41;
    place(now, 0);
  }

  function hop(name, text) {
    clearTimeout(timers.stop);
    hold();
    mood(name);
    say(text);
    after('stop', 1400, () => mood('calm'));
  }

  function news({ errors, path }) {
    const before = last;
    last = { errors, path };
    box.classList.toggle('worried', errors > 0);
    if (!on || before.path !== path) return;
    if (errors > before.errors) hop('alarm', errors === 1 ? '1 error!' : errors + ' errors!');
    else if (!errors && before.errors) hop('happy', 'All fixed!');
  }

  function poke() {
    const asleep = box.dataset.mood === 'nap';
    wake();
    if (last.errors) { hop('alarm', 'Look here!'); click(); return; }
    hop('happy', asleep ? 'I am awake!' : '♥');
  }

  function show() {
    box.hidden = !on;
    $('petb').textContent = 'Clawd: ' + (on ? 'on' : 'off');
    $('petb').setAttribute('aria-pressed', on);
  }

  function init(openProblems) {
    click = openProblems;
    try { on = localStorage.getItem(STORE) !== 'off'; } catch (e) {}
    box = document.createElement('div');
    box.id = 'pet';
    box.innerHTML = `<span id="petsay" role="status"></span><button aria-label="Clawd">${draw()}<i aria-hidden="true">z</i></button>`;
    $('blocks').append(box);
    box.querySelector('button').onclick = poke;
    mood('calm');
    show();
    $('petb').onclick = () => {
      on = !on;
      try { localStorage.setItem(STORE, on ? 'on' : 'off'); } catch (e) {}
      show();
      if (on) { settle(); wake(); }
    };
    // Keeps it in reach when the panel gets smaller.
    const settle = () => {
      if (!box.offsetWidth) return;
      const [from, to] = range();
      if (x < from || x > to) { clearTimeout(timers.stop); mood('calm'); place(Math.min(to, Math.max(from, x)), 0); }
    };
    new ResizeObserver(settle).observe($('blocks'));
    addEventListener('pointerdown', wake, true);
    addEventListener('keydown', wake, true);
    wake();
    after('walk', 3000, walk);
  }

  window.Pet = { init, news };
}

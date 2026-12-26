/*
 * "Find a block…" in the right-click menu: searches every block of the
 * toolbox and puts the chosen one where the menu was opened, joined to the
 * clicked block when it fits there. "Show in toolbox" goes the other way: it
 * opens the group a block comes from, at that block.
 */
{
  const $ = (id) => document.getElementById(id);
  const LIMIT = 60;
  let blocks = null; // [{ json, text, where, colour, words }], made on first use
  let all = []; // those of the open class, then the toolbox
  let shown = [];
  let ws = null;
  let place = null; // { block, at }: where the menu was opened

  // ---- the list ----

  // Blocks that hold Java text are found by that text.
  const textOf = (block) => (!block.src_ ? block.toString() : block.src_.t.map((x) => (
    typeof x === 'string' ? x : x.f ? block.getFieldValue(x.f)
      : x.v && block.getInputTargetBlock(x.v) ? textOf(block.getInputTargetBlock(x.v)) : ' ')).join('').replace(/\s+/g, ' ').trim());
  const wordsOf = (block, text, where) => (text + ' ' + where + ' ' + block.type.replace(/_/g, ' ') +
    ' ' + Blockly.Tooltip.getTooltipOfObject(block)).toLowerCase();

  // The different blocks of the open class, most used first, without what
  // stands inside or below them.
  function inClass() {
    const seen = new Map();
    for (const block of ws.getAllBlocks(true)) {
      // A second function or field of the same name would not compile.
      if (block.isShadow() || /^(java_class|java_member|java_expr|forge_class|forge_function)$/.test(block.type) ||
        block.src_?.k === 'comment') continue;
      const text = textOf(block);
      const key = block.type + ' ' + text;
      if (seen.has(key)) { seen.get(key).n++; continue; }
      const json = structuredClone(Blockly.serialization.blocks.save(block,
        { addNextBlocks: false, saveIds: false }));
      delete json.collapsed;
      if (json.extraState?.x) delete json.extraState.x;
      for (const i of block.inputList) {
        if (i.type === Blockly.inputs.inputTypes.STATEMENT && i.name !== 'ANN') delete json.inputs?.[i.name];
      }
      seen.set(key, { json, text, key, n: 1, colour: block.getColour(), words: wordsOf(block, text, 'in this class') });
    }
    const list = [...seen.values()].sort((a, b) => b.n - a.n);
    for (const b of list) b.where = 'In this class' + (b.n > 1 ? ' · ' + b.n + ' times' : '');
    return list;
  }

  // Tells apart the toolbox blocks of one type, like if and if / else.
  // return, throw, break… share one kind and differ by their first word.
  const kindName = (type, src, field) => type + ' ' + (src?.k || '') + (src?.k !== 'exit' ? ''
    : ' ' + /^\w*/.exec(typeof src.t[0] === 'string' ? src.t[0] : field(src.t[0].f) || '')[0]);
  const kindOf = (block) => kindName(block.type, block.src_, (f) => block.getFieldValue(f));
  const shapeOf = (block) => (block.src_
    ? block.src_.t.map((x) => x.f || x.v || (typeof x.d === 'string' && x.d !== 'ANN' ? x.d : ''))
    : block.inputList.map((i) => i.name)).filter(Boolean).join();

  function collect(toolbox) {
    const out = [];
    const probe = new Blockly.Workspace();
    const add = (item, where, nth) => {
      const block = item.blockxml
        ? Blockly.Xml.domToBlock(Blockly.utils.xml.textToDom(item.blockxml), probe)
        : Blockly.serialization.blocks.append(item, probe);
      const json = Blockly.serialization.blocks.save(block, { saveIds: false });
      const text = textOf(block);
      out.push({ json, text, where, nth, kind: kindOf(block), shape: shapeOf(block),
        key: block.type + ' ' + text,
        colour: block.getColour(), words: wordsOf(block, text, where) });
      block.dispose();
    };
    const walk = (items, where) => {
      let nth = 0; // place among the blocks of this group
      for (const item of items) {
        if (item.kind === 'category') {
          walk(item.contents, where ? where + ' › ' + item.name : item.name);
        } else if (item.kind === 'block') add(item, where, nth++);
      }
    };
    Blockly.Events.disable();
    try {
      walk(toolbox, '');
      // Every event by name, not only the one the toolbox block starts with.
      for (const [id, e] of Object.entries(ForgeBlocks.EVENTS)) {
        out.push({ json: { type: 'forge_event_handler', fields: { CATEGORY: e.category, EVENT: id } },
          text: 'when ' + e.type, where: 'Global triggers › events', colour: '#5b67a5',
          words: ('when event ' + e.type + ' ' + (e.doc || '')).toLowerCase() });
      }
    } finally {
      Blockly.Events.enable();
      probe.dispose();
    }
    return out;
  }

  function search() {
    const want = $('ftext').value.toLowerCase().split(/\s+/).filter(Boolean);
    const found = all.filter((b) => want.every((w) => b.words.includes(w)));
    // Without words the class comes first; with words, the blocks whose own
    // text has them, before tooltip matches.
    const own = (b) => want.every((w) => b.text.toLowerCase().includes(w));
    if (want.length) found.sort((a, b) => own(b) - own(a));
    shown = found.slice(0, LIMIT);
    $('flist').replaceChildren(...shown.map((b) => {
      const li = document.createElement('li');
      const button = document.createElement('button');
      button.type = 'button';
      button.style.borderInlineStartColor = b.colour;
      const text = document.createElement('b');
      text.textContent = b.text.length > 90 ? b.text.slice(0, 90) + '…' : b.text;
      const where = document.createElement('small');
      where.textContent = b.where;
      button.append(text, where);
      button.onclick = () => insert(b);
      li.append(button);
      return li;
    }));
    $('flist').scrollTop = 0;
    $('fcount').textContent = !found.length ? 'No block has these words.'
      : found.length > LIMIT ? 'First ' + LIMIT + ' of ' + found.length + ' blocks. Type more to narrow it down.'
        : found.length + (found.length === 1 ? ' block' : ' blocks');
  }

  // ---- putting it in ----

  // Same types on both sides: an unchecked statement is not a class member.
  const fits = (a, b) => {
    if (!a || !b) return false;
    const [x, y] = [a.getCheck(), b.getCheck()];
    return !x && !y ? true : !!x && !!y && x.some((t) => y.includes(t));
  };

  function join(target, block) {
    const { previousConnection: top, outputConnection: value } = block;
    if (value) {
      // On custom code: takes its place.
      const spot = target.type === 'java_expr' && target.outputConnection.targetConnection;
      if (spot && ws.connectionChecker.canConnect(spot, value, false)) {
        target.dispose();
        spot.connect(value);
        return true;
      }
      const input = target.inputList.find((i) => i.type === Blockly.inputs.inputTypes.VALUE &&
        (!i.connection.targetBlock() || i.connection.targetBlock().isShadow()) &&
        ws.connectionChecker.canConnect(i.connection, value, false));
      input?.connection.connect(value);
      return !!input;
    }
    if (block.type === 'java_ann' && target.type === 'java_member') {
      // Above the member; JavaBlocks.watch moves it in.
      const above = target.previousConnection.targetConnection;
      if (above) above.connect(top);
      if (!target.previousConnection.isConnected()) block.nextConnection.connect(target.previousConnection);
      return true;
    }
    if (top && fits(target.nextConnection, top)) {
      target.nextConnection.connect(top);
      return true;
    }
    const body = top && target.inputList.find((i) =>
      i.type === Blockly.inputs.inputTypes.STATEMENT && fits(i.connection, top));
    if (!body) return false;
    const last = body.connection.targetBlock()?.lastConnectionInStack(false);
    (last && fits(last, top) ? last : body.connection).connect(top);
    return true;
  }

  function insert(found) {
    $('find').close();
    Blockly.Events.setGroup(true);
    try {
      const block = Blockly.serialization.blocks.append(
        { ...structuredClone(found.json), x: place.at.x, y: place.at.y }, ws, { recordUndo: true });
      const target = place.block && ws.getBlockById(place.block);
      const joined = !!target && join(target, block);
      if (!joined) block.bumpNeighbours();
      Blockly.common.setSelected(block);
      ws.centerOnBlock(block.id);
    } finally { Blockly.Events.setGroup(false); }
  }

  // ---- where a block is in the toolbox ----

  // The kinds the toolbox has, without building its blocks.
  function kindsIn(items, out = new Set()) {
    for (const i of items) {
      if (i.kind === 'category') kindsIn(i.contents, out);
      else if (i.kind === 'block') {
        out.add(kindName(i.type || /type="([^"]+)/.exec(i.blockxml)[1], i.extraState, (f) => i.fields[f]));
      }
    }
    return out;
  }

  function show(block) {
    blocks = blocks || collect(open.toolbox);
    const shape = shapeOf(block);
    const text = textOf(block);
    const near = (b) => (b.shape === shape ? 2 : 0) + (b.text === text ? 1 : 0);
    const found = blocks.filter((b) => b.kind === kindOf(block))
      .reduce((a, b) => (near(b) > near(a) ? b : a));
    const toolbox = ws.getToolbox();
    const pathOf = (item) => (item.getParent() ? pathOf(item.getParent()) + ' › ' : '') + item.getName();
    const group = toolbox.getToolboxItems().find((i) => i.getName && pathOf(i) === found.where);
    if (!group) return;
    open.beforeShow();
    for (let up = group.getParent(); up; up = up.getParent()) up.setExpanded(true);
    toolbox.clearSelection(); // the same group again still opens
    toolbox.setSelectedItem(group);
    group.getDiv().scrollIntoView({ block: 'nearest' });
    // After the page has made room for the list.
    requestAnimationFrame(() => requestAnimationFrame(() => {
      const list = toolbox.getFlyout().getWorkspace();
      const y = (b) => b.getRelativeToSurfaceXY().y;
      const it = list.getTopBlocks(false).sort((a, b) => y(a) - y(b))[found.nth];
      if (!it) return;
      list.scrollbar?.setY(Math.max(0, y(it) * list.scale - 60));
      const root = it.getSvgRoot();
      root.classList.add('here');
      setTimeout(() => root.classList.remove('here'), 4000);
    }));
  }

  function open(block, event) {
    let at;
    if (event?.clientX !== undefined) {
      at = Blockly.utils.svgMath.screenToWsCoordinates(ws,
        new Blockly.utils.Coordinate(event.clientX, event.clientY));
    } else {
      const spot = block?.getRelativeToSurfaceXY() || { x: 30, y: 30 };
      at = { x: spot.x + 30, y: spot.y + 30 };
    }
    place = { block: block?.id, at };
    $('ftext').value = '';
    blocks = blocks || collect(open.toolbox);
    const mine = inClass();
    const have = new Set(mine.map((b) => b.key));
    all = [...mine, ...blocks.filter((b) => !have.has(b.key))];
    search();
    $('find').showModal();
    $('ftext').focus();
  }

  // beforeShow makes the toolbox visible.
  function init(workspace, toolbox, beforeShow) {
    ws = workspace;
    open.toolbox = toolbox;
    open.beforeShow = beforeShow;
    const kinds = kindsIn(toolbox);
    const { registry, ScopeType } = Blockly.ContextMenuRegistry;
    for (const [id, scopeType] of [['find_block', ScopeType.BLOCK], ['find_space', ScopeType.WORKSPACE]]) {
      registry.register({
        id, scopeType, weight: -1, // first in the menu
        displayText: 'Find a block…',
        preconditionFn: ({ block }) => (block?.isInFlyout ? 'hidden' : 'enabled'),
        callback: ({ block }, event) => open(block, event),
      });
    }
    registry.register({
      id: 'show_in_toolbox', scopeType: ScopeType.BLOCK, weight: -0.5,
      displayText: ({ block }) => (kinds.has(kindOf(block)) ? 'Show in toolbox' : 'Not in the toolbox'),
      preconditionFn: ({ block }) => (block.isInFlyout ? 'hidden'
        : kinds.has(kindOf(block)) ? 'enabled' : 'disabled'),
      callback: ({ block }) => show(block),
    });
    $('ftext').oninput = search;
    $('fclose').onclick = () => $('find').close();
    $('find').onkeydown = (e) => {
      const list = [...$('flist').querySelectorAll('button')];
      const at = list.indexOf(document.activeElement);
      if (e.key === 'Enter' && document.activeElement === $('ftext')) {
        e.preventDefault();
        if (shown[0]) insert(shown[0]);
      } else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        e.preventDefault();
        (list[at + (e.key === 'ArrowDown' ? 1 : -1)] || (at < 1 ? $('ftext') : list[at])).focus();
      }
    };
  }

  window.FindBlock = {
    init,
    // Every block of the toolbox, as the search sees it.
    all: () => (blocks = blocks || collect(open.toolbox)),
    forget: () => { blocks = null; },
  };
}

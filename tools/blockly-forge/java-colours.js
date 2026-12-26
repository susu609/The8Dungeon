/**
 * Java colouring in the style of IntelliJ IDEA
 * (Darcula). One token at a time, but with the
 * scopes in mind, so fields, declarations and
 * static members get their own colour.
 *
 * JavaColours.classes(code) returns one CSS class
 * name (or '') per character.
 */
const JavaColours = (() => {
  const KEYWORDS = new Set(('abstract assert boolean break byte case catch ' +
    'char class continue default do double else enum extends final finally ' +
    'float for if implements import instanceof int interface long native new ' +
    'null package private protected public return short static strictfp super ' +
    'switch synchronized this throw throws transient true false try void ' +
    'volatile while var record yield').split(' '));
  const PRIMITIVES = new Set(('boolean byte char double float int long short ' +
    'var').split(' '));
  const TOKEN = new RegExp([
    '(\\/\\*\\*(?!\\/)[^]*?(?:\\*\\/|$))', // 1 javadoc
    '(\\/\\/[^\\n]*|\\/\\*[^]*?(?:\\*\\/|$))', // 2 comment
    '("""[^]*?"""|"(?:\\\\.|[^"\\\\\\n])*"?|\'(?:\\\\.|[^\'\\\\\\n])*\'?)', // 3
    '(@(?!interface\\b)[A-Za-z_][\\w.]*)', // 4 annotation
    '(\\.?\\b\\d(?:[\\w.]|(?<=[eE])[+-])*)', // 5 number
    '([A-Za-z_$][\\w$]*)', // 6 word
    '(->|::|\\.\\.\\.|[^\\s\\w])', // 7 sign
  ].join('|'), 'g');
  const KINDS = ['', 'doc', 'comment', 'string', 'ann', 'num', 'word', 'sign'];

  function tokens(code) {
    const out = [];
    for (const m of code.matchAll(TOKEN)) {
      const k = m.findIndex((g, i) => i > 0 && g !== undefined);
      out.push({ kind: KINDS[k], text: m[0], at: m.index });
    }
    return out;
  }

  const isConstant = (w) => /^[A-Z][A-Z0-9]*(_[A-Z0-9]*)*$/.test(w) &&
    w.length > 1;
  const isType = (w) => /^[A-Z]/.test(w);

  // Walks the tokens and gives each word its class. Runs twice: the first
  // walk only learns the names of fields and static methods.
  function walk(toks, names) {
    const newFrame = (type) => ({ type, locals: new Set(), start: 0,
      parens: 0, init: false, isStatic: false, field: false });
    const stack = [Object.assign(newFrame('class'), { top: true })];
    const parens = [];
    let closedNew = false;
    let importing = false;
    const word = (t) => t && t.kind === 'word';
    const sign = (t, s) => t && t.kind === 'sign' && t.text === s;
    const top = () => stack[stack.length - 1];
    const isLocal = (w) => stack.some((f) => f.locals.has(w));

    toks.forEach((t, i) => {
      const prev = toks[i - 1];
      const next = toks[i + 1];
      const f = top();
      if (t.kind === 'sign') {
        if (t.text === ',' || t.text === ';') t.cls = 'k';
        if (t.text === '(') {
          let j = i - 1;
          if (sign(toks[j], '>')) while (j > 0 && !sign(toks[j], '<')) j--;
          if (sign(toks[j], '<')) j--;
          while (word(toks[j]) && sign(toks[j - 1], '.')) j -= 2;
          parens.push({ isNew: word(toks[j - 1]) &&
              toks[j - 1].text === 'new',
            ann: prev && prev.kind === 'ann' });
          f.parens++;
        } else if (t.text === ')') {
          closedNew = (parens.pop() || {}).isNew;
          f.parens = Math.max(0, f.parens - 1);
        } else if (t.text === '{') {
          let type = 'code';
          if (sign(prev, ')') && closedNew) type = 'class';
          else if (f.type === 'class' && !f.init) {
            for (let j = i - 1; j >= f.start; j--)
              if (word(toks[j]) && /^(class|interface|enum|record)$/
                .test(toks[j].text)) type = 'class';
          }
          stack.push(Object.assign(newFrame(type), { start: i + 1 }));
        } else if (t.text === '}') {
          if (stack.length > 1) stack.pop();
          const p = top();
          if (p.type === 'class' && !p.init) member(p, i + 1);
        } else if (t.text === ';') {
          importing = false;
          if (f.type === 'class' && !f.parens) member(f, i + 1);
        } else if (t.text === '=' && f.type === 'class' && !f.parens) {
          f.init = true;
        }
        return;
      }
      if (t.kind !== 'word') return;
      const w = t.text;
      const call = sign(next, '(');
      const dotted = sign(prev, '.');
      if (KEYWORDS.has(w) && !dotted &&
          !(w === 'record' && (call || !word(next))) &&
          !(w === 'yield' && !word(next))) {
        t.cls = 'k';
        if (w === 'import' || w === 'package') importing = true;
        if (w === 'static') f.isStatic = true;
        return;
      }
      if (importing) return;
      // Name in "attribute = value" of an annotation.
      if ((parens[parens.length - 1] || {}).ann && sign(next, '=')) {
        t.cls = 'at';
        return;
      }
      const typed = prev && (
        (word(prev) && (isType(prev.text) || PRIMITIVES.has(prev.text))) ||
        (sign(prev, '>') && prev.tight) || // "List<X> name", not "a > b"
        sign(prev, ']') || sign(prev, '...'));
      const inClass = f.type === 'class' && !f.init;
      if (call) {
        const declares = inClass && !f.parens && !dotted &&
          (typed || (word(prev) && /^(void|public|private|protected)$/
            .test(prev.text)) || sign(prev, '}') || sign(prev, ';') ||
            sign(prev, '{') || (prev && prev.kind === 'doc')) &&
          !isConstant(w);
        if (declares) {
          t.cls = 'f';
          if (f.isStatic) names.staticMethods.add(w);
        } else if (dotted ? word(toks[i - 2]) && isType(toks[i - 2].text) &&
            !isConstant(toks[i - 2].text) : names.staticMethods.has(w)) {
          t.cls = 'sm';
        } else if (isConstant(w) && inClass) t.cls = 'sf';
        return;
      }
      if (inClass && !f.parens && !f.top &&
          /^[=;,]$/.test(next ? next.text : '') &&
          (typed || (f.field && sign(prev, ',')))) {
        f.field = true;
        names.fields.set(w, f.isStatic || names.fields.get(w) === true);
        t.cls = f.isStatic ? 'sf' : 'fi';
        return;
      }
      if (isConstant(w)) { t.cls = 'sf'; return; }
      if (/^[A-Z]\d?$/.test(w)) { t.cls = 'tp'; return; }
      if (isType(w)) return;
      if ((typed && !dotted) || sign(next, '->')) {
        f.locals.add(w);
        return;
      }
      if (dotted) {
        // Not a package segment such as net.minecraft in net.minecraft.X.
        if (!t.pkg) t.cls = names.fields.get(w) && word(toks[i - 2]) &&
          isType(toks[i - 2].text) ? 'sf' : 'fi';
        return;
      }
      if (sign(next, '.') && !names.fields.has(w) && !isLocal(w)) {
        let j = i;
        while (word(toks[j]) && !isType(toks[j].text) &&
          sign(toks[j + 1], '.')) j += 2;
        if (j - i >= 4 && word(toks[j]) && isType(toks[j].text))
          for (let q = i; q < j; q++) toks[q].pkg = true;
        return;
      }
      if (names.fields.has(w) && !isLocal(w))
        t.cls = names.fields.get(w) ? 'sf' : 'fi';
    });

    function member(frame, start) {
      Object.assign(frame, { start, init: false, isStatic: false,
        field: false, locals: new Set() });
    }
  }

  function classes(code) {
    const toks = tokens(code);
    toks.forEach((t) => {
      t.tight = t.text === '>' && !/\s/.test(code[t.at - 1] || ' ');
    });
    const names = { fields: new Map(), staticMethods: new Set() };
    const solid = toks.filter((t) => t.kind !== 'comment' && t.kind !== 'doc');
    walk(solid, names);
    for (const t of solid) delete t.cls;
    walk(solid, names);
    const out = new Array(code.length).fill('');
    const paint = (from, text, cls) => out.fill(cls, from, from + text.length);
    const inside = (t, re, cls) => {
      for (const m of t.text.matchAll(re)) paint(t.at + m.index, m[0], cls);
    };
    for (const t of toks) {
      const cls = { doc: 'd', comment: 'c', string: 's', ann: 'a',
        num: 'n' }[t.kind] || t.cls;
      if (cls) paint(t.at, t.text, cls);
      if (t.kind === 'string')
        inside(t, /\\(?:u[0-9a-fA-F]{4}|[0-7]{1,3}|.)/g, 'k');
      if (t.kind === 'doc') {
        inside(t, /<\/?[a-zA-Z][^>\n]*>/g, 'dh');
        inside(t, /@[a-zA-Z]+/g, 'dt');
      }
      if (t.kind === 'doc' || t.kind === 'comment')
        inside(t, /\b(?:TODO|FIXME)\b[^\n]*/g, 'td');
    }
    return out;
  }

  return { classes };
})();
if (typeof module !== 'undefined') module.exports = JavaColours;

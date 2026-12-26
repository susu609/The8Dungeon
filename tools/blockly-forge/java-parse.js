/*
 * Reads existing Java source into blocks, without losing a character.
 *
 * Every block carries a template (extraState.t): the source text of that
 * statement cut into literals, fields and bodies.
 *   "text"                    printed as is
 *   { f, l, r }               field f, label l; r = original text when the
 *                             field shows a one-line version of it
 *   { v, l }                  value input v: a java_expr block, or any value
 *   { d, l, s, i, nb, m }     statement input d: s = 'b' own lines,
 *                             'i' same line, 'e' empty braces; i = indent;
 *                             nb = no braces in the source; m = members
 *   { imp }                   where new imports go
 *   { d: 'ANN', ann: 1 }      slot for java_ann blocks, one per annotation,
 *                             and for the comment of a class;
 *                             their extraState.w is the text up to the next
 *                             annotation or the declaration, when not '\n'
 * extraState.k is the kind (colour, label), g the blank lines above it
 * (-1: on the same line as the block before), x extra indent.
 * Expressions stay text, in a java_expr block of their own.
 */
(function (root) {
  const TOKEN = /(\/\/[^\n]*|\/\*[^]*?\*\/)|("""[^]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|([A-Za-z_$][\w$]*)|(\d[\w.]*)|(->|::|==|!=|<=|>=|&&|\|\||\+\+|--|[-+*/%&|^]=|[^\s])/g;
  const OPEN = new Map([['(', ')'], ['[', ']'], ['{', '}']]);
  const MODIFIERS = new Set(('public protected private static final abstract default ' +
    'synchronized native strictfp transient volatile sealed').split(' '));
  const ASSIGN = /^([-+*/%&|^]?=)$/;

  // One-line version of a piece of source, for a text field.
  function flat(text) {
    let out = '';
    let last = 0;
    const gap = (s) => {
      if (/^\s+$/.test(s) && s.includes('\n')) return '\n';
      return s.replace(/\s+/g, ' ');
    };
    for (const m of text.matchAll(TOKEN)) {
      out += gap(text.slice(last, m.index));
      out += !m[1] ? m[0] : m[1].startsWith('//')
        ? '/* ' + m[1].slice(2).trim().replace(/\*\//g, '* /') + ' */' : m[1].replace(/\s+/g, ' ');
      last = m.index + m[0].length;
    }
    return (out + gap(text.slice(last))).replace(/([([])\n/g, '$1').replace(/\n(?=[.)\]])/g, '')
      .replace(/\n/g, ' ').trim();
  }
  const flatComment = (text) => text.split('\n')
    .map((s) => s.trim().replace(/^(\/\/+|\*+(?!\/))\s?/, '')).join(' ').trim();
  const show = (item) => item.r === undefined ? null
    : item.c ? flatComment(item.r) : flat(item.r);

  function parser(src) {
    const toks = [];
    const comments = [];
    for (const m of src.matchAll(TOKEN)) {
      const t = { v: m[0], a: m.index, b: m.index + m[0].length,
        w: !!m[3], s: !!m[2] };
      (m[1] ? comments : toks).push(t);
    }
    const pair = new Map();
    const stack = [];
    toks.forEach((t, i) => {
      if (t.s) return;
      if (OPEN.has(t.v)) stack.push(i);
      else if (/^[)\]}]$/.test(t.v)) {
        const o = stack.pop();
        if (o === undefined || OPEN.get(toks[o].v) !== t.v) {
          throw new Error('Unbalanced ' + t.v + ' on line ' + src.slice(0, t.a).split('\n').length);
        }
        pair.set(o, i);
      }
    });
    if (stack.length) throw new Error('Unclosed ' + toks[stack[0]].v);

    const ownMethods = new Set();
    const v = (i) => (toks[i] && !toks[i].s ? toks[i].v : undefined);
    const lineStart = (p) => src.lastIndexOf('\n', p - 1) + 1;
    const indentOf = (p) => /^ */.exec(src.slice(lineStart(p)))[0].length;
    const sameLine = (a, b) => !src.slice(a, b).includes('\n');
    const newlines = (a, b) => src.slice(a, b).split('\n').length - 1;
    // Indent relative to base; \v = one column left of it.
    const strip = (text, base) => (base ? text.replace(/\n( *)(?=[^\n ]|$)/g, (m, s, at) =>
      at + m.length === text.length && !s ? m : '\n' + (s.length < base ? '\v'.repeat(base - s.length) : s.slice(base))) : text);
    // First comment starting at or after p.
    const commentFrom = (p) => {
      let lo = 0;
      let hi = comments.length;
      while (lo < hi) {
        const mid = (lo + hi) >> 1;
        if (comments[mid].a < p) lo = mid + 1; else hi = mid;
      }
      return comments[lo];
    };
    // End of a statement, with the comment that follows on its line.
    const withTail = (end, limit) => {
      const c = commentFrom(end);
      if (!c || c.b > limit || !/^[ \t]*$/.test(src.slice(end, c.a))) return end;
      return /^[ \t]*(\n|$)/.test(src.slice(c.b)) ? c.b : end;
    };
    // Index of the first token from i to j (excluded) that passes, outside brackets.
    const seek = (i, j, test) => {
      for (; i < j; i = (pair.get(i) ?? i) + 1) if (test(v(i), i)) return i;
      return -1;
    };

    // A node: { a, b, json }. holes: fields { a, b, f, l } and bodies.
    function node(type, k, a, b, holes) {
      const base = indentOf(a);
      const t = [];
      const fields = {};
      const inputs = {};
      let pos = a;
      let n = 0;
      const lit = (to) => { if (to > pos) t.push(strip(src.slice(pos, to), base)); pos = to; };
      for (const h of holes) {
        if (h.imp) { lit(h.a); t.push({ imp: 1 }); continue; }
        lit(h.a);
        const { a: ha, b: hb, kids, abs, ...item } = h;
        if (item.ann) {
          const next = kids.reduceRight((below, kid) => (
            below ? { ...kid, next: { block: below } } : kid), null);
          if (next) inputs[item.d] = { block: next };
        } else if (kids) {
          item.d = 'D' + n++;
          if (abs !== undefined) item.i = abs - base;
          else if (kids.length && indentOf(kids[0].a) !== base) item.x = indentOf(kids[0].a) - base;
          let next;
          for (const kid of [...kids].reverse()) {
            next = next ? { ...kid.json, next: { block: next } } : kid.json;
          }
          if (next) inputs[item.d] = { block: next };
          if (item.s === 'e' && hb > ha) item.w = strip(src.slice(ha, hb), base);
        } else {
          const raw = strip(src.slice(ha, hb), base);
          const text = item.c ? flatComment(raw) : flat(raw);
          const name = item.f || 'T' + n++;
          if (item.v) {
            item.v = name;
            delete item.f;
            const code = { f: 'CODE', l: 'code', ...(text !== raw ? { r: raw } : {}) };
            inputs[name] = { block: { type: 'java_expr', extraState: { k: 'expr', t: [code] },
              fields: { CODE: text } } };
          } else {
            if (text !== raw) item.r = raw;
            item.f = name;
            fields[name] = text;
          }
        }
        t.push(item);
        pos = hb;
      }
      lit(b);
      const json = { type, extraState: { k, t }, fields };
      if (Object.keys(inputs).length) json.inputs = inputs;
      return { a, b, json };
    }

    // A braced body between tokens o and c. parse(i, j, a, b) lists the kids.
    function braces(o, parse, more) {
      const c = pair.get(o);
      const from = toks[o].b;
      const to = toks[c].a;
      const start = withTail(from, to);
      const kids = parse(o + 1, c, start, to);
      if (!kids.length) return { a: start, b: to, s: 'e', kids, ...more };
      if (sameLine(start, kids[0].a)) {
        gaps(kids, kids[0].a);
        return { a: kids[0].a, b: kids.at(-1).b, s: 'i', kids, ...more };
      }
      const first = src.indexOf('\n', start) + 1;
      gaps(kids, first);
      return { a: first, b: kids.at(-1).b, s: 'b', abs: indentOf(kids[0].a), kids, ...more };
    }
    // Blank lines above each kid.
    function gaps(kids, from) {
      let end = from;
      kids.forEach((kid, i) => {
        const g = newlines(end, kid.a) - (i ? 1 : 0);
        if (g) kid.json.extraState.g = g;
        const x = indentOf(kid.a) - indentOf(kids[0].a);
        if (x) kid.json.extraState.x = x;
        end = kid.b;
      });
    }

    // Statements or members between tokens i and j, comments included.
    function list(type, one) {
      return (i, j, a, b) => {
        const kids = [];
        let pos = a;
        for (;;) {
          const stop = i < j ? toks[i].a : b;
          let c = commentFrom(pos);
          if (c && c.a < stop) {
            const run = [c];
            // Lines of // directly under each other are one comment.
            while (c.v.startsWith('//')) {
              const next = commentFrom(c.b);
              if (!next || next.a >= stop || !next.v.startsWith('//') ||
                newlines(c.b, next.a) !== 1) break;
              run.push(c = next);
            }
            const end = run.at(-1).b;
            kids.push(node(type, 'comment', run[0].a, end, [commentHole(run[0].a, end)]));
            pos = end;
            continue;
          }
          if (i >= j) return kids;
          const kid = one(i, j, b);
          kids.push(kid);
          i = kid.next;
          pos = kid.b;
        }
      };
    }
    const commentBetween = (a, b) => { const c = commentFrom(a); return c && c.a < b; };
    const commentHole = (a, b) => {
      const text = src.slice(a, b);
      const head = /^(\/\*+|\/\/+)[ \t]*/.exec(text)[0].length;
      const tail = text.startsWith('//') ? 0 : /\s*\*+\/$/.exec(text)[0].length;
      return { a: a + head, b: Math.max(a + head, b - tail), f: 'DOC', c: 1, l: '//' };
    };

    // Statement bodies inside an expression (lambda, anonymous class,
    // switch expression), when they take more than one line.
    function bodiesIn(i, j) {
      const out = [];
      for (let k = i; k < j; k++) {
        if (v(k) !== '{' || sameLine(toks[k].a, toks[pair.get(k)].b)) continue;
        let h = null;
        if (v(k - 1) === '->') h = braces(k, stmts, { l: 'do', lam: 1 });
        else if (v(k - 1) === ')') {
          let o = k - 1;
          while (pair.get(o) !== k - 1) o--;
          if (v(o - 1) === 'switch') h = braces(k, cases, { l: '' });
          else {
            let n = o - 1;
            while (n >= i && (toks[n].w || /^[.<>,?]$/.test(v(n))) && v(n) !== 'new') n--;
            if (v(n) === 'new') h = braces(k, members, { l: '', m: 1 });
          }
        }
        if (h) out.push({ hole: h, open: toks[k].a, close: toks[pair.get(k)].b });
        k = pair.get(k); // array initialisers stay text
      }
      return out;
    }
    // Tokens i..j-1 as a field, split around the bodies inside it.
    function text(i, j, more) {
      if (i >= j) return [];
      const out = [];
      let a = toks[i].a;
      const end = toks[j - 1].b;
      let label = more;
      const piece = (to) => {
        const s = src.slice(a, to);
        const from = a + /^\s*/.exec(s)[0].length;
        const b = a + s.trimEnd().length;
        // Closing brackets alone are not worth a field.
        if (b > from && (label.l || !/^[)\]};,\s]*$/.test(s))) out.push({ a: from, b, ...label });
      };
      for (const h of bodiesIn(i, j)) {
        piece(h.open);
        out.push(h.hole);
        a = h.close;
        label = { l: '' };
      }
      piece(end);
      return out;
    }

    // The same for one expression: a slot for a value, unless bodies split it.
    function expr(i, j, more) {
      const holes = text(i, j, more);
      return holes.length === 1 && !holes[0].kids ? [{ ...holes[0], v: 1 }] : holes;
    }

    // The body of if/for/while: braces, or one statement without them.
    function body(i, j, limit, more) {
      if (v(i) === '{') return { hole: braces(i, stmts, more), end: pair.get(i) + 1 };
      const kid = stmt(i, j, limit);
      const own = !sameLine(toks[i - 1].b, kid.a);
      return {
        hole: { a: own ? lineStart(kid.a) : kid.a, b: kid.b, kids: [kid], nb: 1,
          s: own ? 'b' : 'i', ...(own ? { abs: indentOf(kid.a) } : {}), ...more },
        end: kid.next,
      };
    }

    function leaf(i, end, limit, k, holes) {
      const b = withTail(toks[end].b, limit);
      return { ...node('java_stmt', k, toks[i].a, b, holes), next: end + 1 };
    }

    function stmt(i, j, limit) {
      const start = i;
      const word = v(i);
      const flow = (k, holes, end) => {
        const b = withTail(toks[end - 1].b, limit);
        return { ...node('java_stmt', k, toks[start].a, b, holes), next: end };
      };
      if (word === '{') return flow('block', [braces(i, stmts, { l: 'block' })], pair.get(i) + 1);
      if (word === 'if') {
        const holes = [];
        let label = 'if';
        for (;;) {
          const c = pair.get(i + 1);
          holes.push(...cond(i + 1, c, label));
          const r = body(c + 1, j, limit, { l: 'do' });
          holes.push(r.hole);
          i = r.end;
          if (v(i) !== 'else' || i >= j) return flow('if', holes, i);
          if (v(i + 1) === 'if') { i++; label = 'else if'; continue; }
          const e = body(i + 1, j, limit, { l: 'else' });
          holes.push(e.hole);
          return flow('if', holes, e.end);
        }
      }
      if (word === 'while' || word === 'for' || word === 'synchronized') {
        const c = pair.get(i + 1);
        const r = body(c + 1, j, limit, { l: 'do' });
        return flow(word === 'synchronized' ? 'block' : 'loop',
          [...cond(i + 1, c, word), r.hole], r.end);
      }
      if (word === 'do') {
        const r = body(i + 1, j, limit, { l: 'do' });
        const c = pair.get(r.end + 1);
        return flow('loop', [r.hole, ...cond(r.end + 1, c, 'while')], c + 2);
      }
      if (word === 'switch' && v(pair.get(i + 1) + 1) === '{') {
        const c = pair.get(i + 1);
        return flow('switch', [...cond(i + 1, c, 'switch'), braces(c + 1, cases, { l: '' })],
          pair.get(c + 1) + 1);
      }
      if (word === 'try') {
        const holes = [];
        i++;
        if (v(i) === '(') { holes.push(...cond(i, pair.get(i), 'try')); i = pair.get(i) + 1; }
        holes.push(braces(i, stmts, { l: holes.length ? 'do' : 'try' }));
        i = pair.get(i) + 1;
        while (v(i) === 'catch' || v(i) === 'finally') {
          if (v(i) === 'catch') {
            holes.push(...cond(i + 1, pair.get(i + 1), 'catch'));
            i = pair.get(i + 1);
          }
          holes.push(braces(i + 1, stmts, { l: v(i) === 'finally' ? 'finally' : 'do' }));
          i = pair.get(i + 1) + 1;
        }
        return flow('try', holes, i);
      }
      const typeAt = typeWord(i, j);
      if (typeAt >= 0) { // local class or record
        const o = seek(i, j, (x) => x === '{');
        return flow('class', [{ a: toks[i].a, b: toks[o - 1].b, f: 'HEAD', l: 'local' },
          braces(o, members, { l: '', m: 1 })], pair.get(o) + 1);
      }

      const end = seek(i, j, (x) => x === ';');
      if (end < 0) throw new Error('Statement without ; on line ' + (newlines(0, toks[i].a) + 1));
      if (end === i) return leaf(i, end, limit, 'code', []);
      if (/^(return|throw|yield|break|continue)$/.test(word)) {
        return leaf(i, end, limit, 'exit', end === i + 1
          ? [{ a: toks[i].a, b: toks[i].b, l: '' }] : (/^(break|continue)$/.test(word) ? text : expr)(i + 1, end, { l: word }));
      }
      // Type name = value;
      let n = i;
      while (v(n) === 'final' || v(n) === '@') n += v(n) === '@' ? 2 : 1;
      const name = afterType(n, end);
      if (name > n && toks[name]?.w && (name + 1 === end || v(name + 1) === '=')) {
        const left = { a: toks[i].a, b: toks[name].b, f: 'LEFT', l: 'var' };
        return leaf(i, end, limit, 'var', name + 1 === end ? [left]
          : [left, ...expr(name + 2, end, { f: 'VALUE', l: '=' })]);
      }
      const op = seek(i, end, (x) => ASSIGN.test(x));
      if (op > i) {
        return leaf(i, end, limit, 'var', [
          { a: toks[i].a, b: toks[op - 1].b, f: 'LEFT', l: 'set' },
          ...expr(op + 1, end, { f: 'VALUE', l: v(op) })]);
      }
      const own = toks[i].w && v(i + 1) === '(' && ownMethods.has(word);
      const isCall = v(end - 1) === ')';
      return leaf(i, end, limit, own ? 'own' : isCall ? 'call' : 'code',
        text(i, end, { l: isCall ? 'call' : '' }));
    }
    const cond = (o, c, label) => (c > o + 1
      ? (/^(for|try|catch)$/.test(label) ? text : expr)(o + 1, c, { l: label }) : [{ a: toks[o].b, b: toks[o].b, l: label }]);
    // Token after a type (Foo.Bar<Baz>[]), or i when there is none.
    function afterType(i, j) {
      if (!toks[i]?.w) return i;
      let k = i + 1;
      while (v(k) === '.' && toks[k + 1]?.w) k += 2;
      if (v(k) === '<') {
        let depth = 0;
        for (; k < j; k++) {
          if (v(k) === '<') depth++;
          else if (v(k) === '>' && !--depth) { k++; break; }
          else if (!toks[k].w && !/^[.,?&<>[\]@]$/.test(v(k))) return i;
        }
      }
      while (v(k) === '[' && v(k + 1) === ']') k += 2;
      return k;
    }

    // case X: statements | case X -> body
    function cases(i, j, a, b) {
      return list('java_stmt', (at, to, limit) => {
        const c = seek(at, to, (x) => x === ':' || x === '->');
        const label = c > at + 1 ? text(at + 1, c, { l: 'case' }) : [{ a: toks[at].a, b: toks[at].b, l: '' }];
        if (v(c) === '->') {
          if (v(c + 1) === '{') {
            const end = pair.get(c + 1);
            return { ...node('java_stmt', 'case', toks[at].a, withTail(toks[end].b, limit),
              [...label, braces(c + 1, stmts, { l: 'do' })]), next: end + 1 };
          }
          const end = seek(c + 1, to, (x) => x === ';');
          return { ...node('java_stmt', 'case', toks[at].a, withTail(toks[end].b, limit),
            [...label, ...expr(c + 1, end, { l: '->' })]), next: end + 1 };
        }
        let end = c + 1;
        while (end < to && v(end) !== 'case' && !(v(end) === 'default' && /^(:|->)$/.test(v(end + 1)))) {
          end = (v(end) === '{' ? pair.get(end) : end) + 1;
        }
        const from = withTail(toks[c].b, limit);
        const stop = end < to ? toks[end].a : limit;
        if (end === c + 1) {
          return { ...node('java_stmt', 'case', toks[at].a, from, label), next: end };
        }
        const kids = stmts(c + 1, end, from, stop);
        const own = !sameLine(from, kids[0].a);
        const first = own ? src.indexOf('\n', from) + 1 : kids[0].a;
        gaps(kids, first);
        const hole = { a: first, b: kids.at(-1).b, kids, s: own ? 'b' : 'i', l: 'do', many: 1,
          ...(own ? { abs: indentOf(kids[0].a) } : {}) };
        return { ...node('java_stmt', 'case', toks[at].a, kids.at(-1).b, [...label, hole]), next: end };
      })(i, j, a, b);
    }

    // Index of class/interface/enum/record when a type starts at i.
    function typeWord(i, j) {
      let k = skipMods(i);
      if (v(k) === '@' && v(k + 1) === 'interface') k++;
      if (/^(class|interface|enum)$/.test(v(k)) && toks[k + 1]?.w) return k;
      return v(k) === 'record' && toks[k + 1]?.w && /^[(<]$/.test(v(k + 2)) && k < j ? k : -1;
    }
    function skipAnnotations(i, one) {
      while (v(i) === '@' && v(i + 1) !== 'interface') {
        i += 2;
        while (v(i) === '.') i += 2;
        if (v(i) === '(') i = pair.get(i) + 1;
        if (one) break;
      }
      return i;
    }
    // The annotations from token i up to position end, as a slot.
    function annotations(i, end) {
      const kids = [];
      const a = toks[i]?.a ?? end;
      const base = indentOf(a);
      while (i < toks.length && toks[i].a < end) {
        const next = skipAnnotations(i, true);
        const { json } = node('java_ann', 'ann', toks[i].a, toks[next - 1].b,
          [{ a: toks[i + 1].a, b: toks[next - 1].b, f: 'ANN', l: '@' }]);
        const w = strip(src.slice(toks[next - 1].b, toks[next]?.a ?? end), base);
        if (w !== '\n') json.extraState.w = w;
        kids.push(json);
        i = next;
      }
      return { a, b: end, d: 'ANN', ann: 1, kids };
    }
    function skipMods(i) {
      for (;;) {
        const k = skipAnnotations(i);
        if (k !== i) { i = k; continue; }
        if (MODIFIERS.has(v(i))) { i++; continue; }
        return i;
      }
    }

    function member(i, j, limit, doc, file) {
      const a = toks[i].a;
      const holes = file ? [...file] : [];
      const type = file ? 'java_class' : 'java_member';
      const done = (k, end) => ({
        ...node(type, k, file ? 0 : a, file ? src.length : withTail(toks[end].b, limit), holes),
        next: end + 1 });
      if (v(i) === ';') return done('code', i);
      const afterAnn = skipAnnotations(i);
      // A class always shows its slot; members get one when a block is dropped.
      if (afterAnn > i || file) {
        const slot = annotations(i, toks[afterAnn].a);
        if (doc) {
          const { json } = node('java_member', 'comment', doc.a, doc.b, [commentHole(doc.a, doc.b)]);
          json.extraState.w = strip(src.slice(doc.b, a), indentOf(doc.a));
          slot.kids.unshift(json);
          slot.a = doc.a;
        }
        holes.push(slot);
      }
      const event = src.slice(toks[i].a, toks[afterAnn].a).includes('@SubscribeEvent');

      const tw = typeWord(afterAnn, j);
      if (tw >= 0) {
        const o = seek(tw, j, (x) => x === '{');
        holes.push({ a: toks[afterAnn].a, b: toks[o - 1].b, f: 'HEAD', l: '' });
        const isEnum = v(tw) === 'enum';
        holes.push(braces(o, isEnum ? enumMembers : members, { l: '', m: 1 }));
        return done('class', pair.get(o));
      }
      const mods = skipMods(afterAnn);
      const stop = seek(mods, j, (x) => /^[(=;{]$/.test(x));
      if (v(stop) === '{') {
        const plain = mods === stop; // static { } or a compact constructor
        holes.push({ a: plain && stop === afterAnn ? toks[stop].a : toks[afterAnn].a,
          b: plain && stop === afterAnn ? toks[stop].a : toks[stop - 1].b,
          f: 'HEAD', l: plain ? 'init' : 'constructor' });
        holes.push(braces(stop, stmts, { l: 'do' }));
        return done('function', pair.get(stop));
      }
      if (v(stop) === '(') {
        const name = stop - 1;
        const c = pair.get(stop);
        const ctor = name === mods;
        if (name > afterAnn) {
          holes.push({ a: toks[afterAnn].a, b: toks[name - 1].b, f: 'MODS',
            l: event ? 'event' : ctor ? 'constructor' : 'function' });
        }
        holes.push({ a: toks[name].a, b: toks[name].b, f: 'NAME',
          l: name > afterAnn ? '' : ctor ? 'constructor' : 'function' });
        holes.push({ a: toks[stop].b, b: toks[c].a, f: 'PARAMS', l: '(', e: ')' });
        const o = seek(c + 1, j, (x) => x === '{' || x === ';');
        if (o > c + 1) holes.push({ a: toks[c + 1].a, b: toks[o - 1].b, f: 'THROWS', l: '' });
        if (v(o) === ';') return done('function', o);
        holes.push(braces(o, stmts, { l: 'do' }));
        return done(event ? 'event' : 'function', pair.get(o));
      }
      const end = v(stop) === ';' ? stop : seek(stop, j, (x) => x === ';');
      holes.push({ a: toks[afterAnn].a, b: toks[stop - 1].b, f: 'LEFT', l: 'field' });
      if (v(stop) === '=') holes.push(...expr(stop + 1, end, { f: 'VALUE', l: '=' }));
      return done('field', end);
    }
    const members = list('java_member', member);
    const stmts = list('java_stmt', stmt);
    // The constants of an enum are one block; members follow the first ;
    function enumMembers(i, j, a, b) {
      if (i >= j || v(i) === ';') return members(i, j, a, b);
      const semi = seek(i, j, (x) => x === ';');
      const last = semi < 0 ? j - 1 : semi;
      const start = commentBetween(a, toks[i].a) ? commentFrom(a).a : toks[i].a;
      const end = withTail(toks[last].b, b);
      const first = node('java_member', 'values', start, end,
        [{ a: start, b: semi < 0 ? toks[last].b : toks[last - 1].b, f: 'VALUES', l: 'values' }]);
      return [first, ...members(last + 1, j, end, b)];
    }

    function file() {
      const holes = [];
      let i = 0;
      if (v(0) === 'package') {
        const end = seek(0, toks.length, (x) => x === ';');
        holes.push({ a: toks[1].a, b: toks[end - 1].b, f: 'PACKAGE', l: 'package' });
        i = end + 1;
      }
      const from = i;
      while (v(i) === 'import') i = seek(i, toks.length, (x) => x === ';') + 1;
      if (i > from) {
        holes.push({ a: toks[from].a, b: toks[i - 1].b, f: 'IMPORTS', l: 'imports', n: 1 });
      }
      holes.push({ a: i ? toks[i - 1].b : 0, imp: 1 });
      if (typeWord(i, toks.length) < 0) throw new Error('No class in this file');
      // Names of the methods, so calls to them stand out.
      for (let k = i; k < toks.length; k++) {
        if (toks[k].w && v(k + 1) === '(' && /^([\w$]+|[>\]])$/.test(v(k - 1) || '') &&
          !/^(new|return|throw|else|do|case|yield)$/.test(v(k - 1))) {
          const after = v(pair.get(k + 1) + 1);
          if (after === '{' || after === 'throws' || after === ';') ownMethods.add(v(k));
        }
      }
      let doc = null;
      const stop = toks[i].a;
      const c = comments.filter((x) => x.a >= (i ? toks[i - 1].b : 0) && x.b <= stop).at(-1);
      if (c && c.v.startsWith('/*')) doc = c;
      const n = member(i, toks.length, src.length, doc, holes);
      return n.json;
    }
    // One statement or member, for the toolbox.
    const one = (kind) => (kind === 'member' ? members : stmts)(0, toks.length, 0, src.length)[0].json;
    return { file, one, slot: () => annotations(0, src.length) };
  }

  const clean = (src) => src.replace(/\r\n?/g, '\n').replace(/^\ufeff/, '');
  const api = {
    // Source text -> one java_class block (Blockly JSON). Throws on bad Java.
    parse: (src) => parser(clean(src)).file(),
    snippet: (src, kind) => parser(src).one(kind),
    // Annotations and the text after them -> their blocks, first to last.
    annotations: (src) => parser(src).slot().kids,
    show,
  };
  if (typeof module !== 'undefined') module.exports = api;
  else root.JavaParse = api;
})(this);

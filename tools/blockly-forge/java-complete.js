/*
 * What can be typed at a place in Java code: names in scope, members after a
 * dot, classes with the import they need. Knows the classes of java-api.js
 * (Minecraft, Forge, Java) and those of the repo, read from their source.
 * Works on tokens, not on a full parse: when a type is unknown it offers less.
 */
(function (root) {
  const words = (s) => new Set(s.split(' '));
  const PRIMITIVES = words('boolean byte char double float int long short void');
  const MODIFIERS = words('public protected private static final abstract default synchronized native ' +
    'strictfp transient volatile sealed');
  const RESERVED = words('assert break case catch class const continue default do else enum extends final ' +
    'finally for goto if implements import instanceof interface new package return static super switch ' +
    'synchronized this throw throws try while true false null var yield record');
  const IN_CODE = ['new', 'true', 'false', 'null', 'this', 'super', 'instanceof', 'int', 'double', 'float', 'boolean', 'long'];
  const IN_HEAD = ['public', 'final', 'abstract', 'class', 'interface', 'enum', 'record', 'extends', 'implements', 'static'];
  const IN_TYPE = ['public', 'private', 'protected', 'static', 'final', 'abstract', 'void', 'int', 'boolean',
    'float', 'double', 'long', 'default', 'synchronized', 'var'];

  // ---- tokens ----

  const TOKEN = /(\/\/[^\n]*|\/\*[^]*?(?:\*\/|$))|("""[^]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|\d[\w.]*|\.\d\w*)|([A-Za-z_$][\w$]*)|(->|::|\.\.\.|&&|\|\||[<>=!]=|\S)/g;
  function lex(text, from = 0) {
    const out = [];
    for (const m of text.matchAll(TOKEN)) {
      if (!m[1]) out.push({ v: m[0], a: m.index + from, b: m.index + from + m[0].length, w: !!m[3], lit: !!m[2] });
    }
    return out;
  }
  const isName = (t) => !!t?.w && !RESERVED.has(t.v) && !PRIMITIVES.has(t.v);
  const OPEN = { __proto__: null, '(': ')', '[': ']', '{': '}' };
  const CLOSE = { __proto__: null, ')': '(', ']': '[', '}': '{' };
  // Index of the bracket that closes toks[i], or the end.
  function closer(toks, i, end = toks.length) {
    for (let n = 0, k = i; k < end; k++) {
      if (!toks[k].lit && OPEN[toks[k].v]) n++;
      else if (!toks[k].lit && CLOSE[toks[k].v] && --n === 0) return k;
    }
    return end;
  }
  function opener(toks, i) {
    for (let n = 0, k = i; k >= 0; k--) {
      if (!toks[k].lit && CLOSE[toks[k].v]) n++;
      else if (!toks[k].lit && OPEN[toks[k].v] && --n === 0) return k;
    }
    return -1;
  }
  // <...> of a type; -1 when it is a comparison.
  function angleEnd(toks, i, end = toks.length) {
    for (let n = 0, k = i; k < end; k++) {
      const { v, w } = toks[k];
      if (v === '<') n++;
      else if (v === '>') { if (--n === 0) return k; } else if (!w && !/^[,.?&[\]@]$/.test(v)) return -1;
    }
    return -1;
  }
  function angleStart(toks, i) {
    for (let n = 0, k = i; k >= 0; k--) {
      const { v, w } = toks[k];
      if (v === '>') n++;
      else if (v === '<') { if (--n === 0) return k; } else if (!w && !/^[,.?&[\]]$/.test(v)) return -1;
    }
    return -1;
  }
  // Pieces of a list between top-level commas.
  function split(toks) {
    const out = [[]];
    let angle = 0;
    for (let i = 0; i < toks.length; i++) {
      const { v, lit } = toks[i];
      if (!lit && OPEN[v]) {
        const e = closer(toks, i);
        out.at(-1).push(...toks.slice(i, e + 1));
        i = e;
        continue;
      }
      if (v === '<' && (angle || angleEnd(toks, i) > 0)) angle++;
      else if (v === '>' && angle) angle--;
      if (v === ',' && !angle) out.push([]);
      else out.at(-1).push(toks[i]);
    }
    return toks.length ? out : [];
  }

  // ---- types ----
  // { c: class or null, n: name, a: arguments, d: array depth, v: is a type variable }

  const plainType = (n, c = null) => ({ c, n, a: [], d: 0 });
  const VOID = 'void';
  function subst(t, map) {
    if (!t || !map) return t;
    if (t.v) {
      if (!(t.n in map)) return t;
      const to = map[t.n];
      return to && t.d ? { ...to, d: to.d + t.d } : to;
    }
    return t.a.length ? { ...t, a: t.a.map((x) => subst(x, map)) } : t;
  }
  const show = (t) => (!t ? '?' : t.n + (t.a.length ? '<' + t.a.map(show).join(', ') + '>' : '') + '[]'.repeat(t.d));

  function create(apiText) {
    const byFqn = new Map();
    const bySimple = new Map(); // simple name -> classes
    const list = [];
    const used = new Map(); // word -> how often the repo says it
    const put = (c) => {
      byFqn.set(c.fqn, c);
      if (!bySimple.has(c.name)) bySimple.set(c.name, []);
      bySimple.get(c.name).push(c);
    };
    const drop = (c) => {
      if (byFqn.get(c.fqn) === c) byFqn.delete(c.fqn);
      const same = bySimple.get(c.name);
      if (same) same.splice(same.indexOf(c), 1);
    };
    const nameParts = (fqn) => {
      const at = fqn.search(/(?:^|\.)[A-Z]/);
      const path = fqn.slice(at > 0 ? at + 1 : 0);
      const top = path.split('.')[0];
      return { fqn, path, name: path.split('.').pop(), pkg: at > 0 ? fqn.slice(0, at) : '',
        top: (at > 0 ? fqn.slice(0, at) + '.' : '') + top };
    };

    // ---- classes of java-api.js ----

    function readType(s) { // written by JavaApi.java
      let i = 0;
      const one = () => {
        if (s[i] === '+' || s[i] === '-') i++;
        if (s[i] === '?') { i++; return null; }
        const m = /^(~?)([\w$.]*[\w$])/.exec(s.slice(i));
        if (!m) { i = s.length; return null; }
        i += m[0].length;
        const c = m[1] ? list[parseInt(m[2], 36)] : null;
        const t = { c, n: c ? c.name : m[2], a: [], d: 0 };
        if (!c && /^[A-Z]\w?$|^[A-Z][A-Z_\d]*$/.test(m[2])) t.v = true;
        if (s[i] === '<') {
          do { i++; t.a.push(one()); } while (s[i] === ',');
          i++;
        }
        while (s.startsWith('[]', i) || s.startsWith('...', i)) {
          i += s[i] === '[' ? 2 : 3;
          t.d++;
        }
        return t;
      };
      return one();
    }
    function cut(s) { // at top-level commas
      const out = [];
      let n = 0;
      let from = 0;
      for (let i = 0; i < s.length; i++) {
        if (s[i] === '<') n++;
        else if (s[i] === '>') n--;
        else if (s[i] === ',' && !n) { out.push(s.slice(from, i)); from = i + 1; }
      }
      if (s) out.push(s.slice(from));
      return out;
    }
    const readVars = (s) => cut(s.slice(1, -1)).map((x) => {
      const at = x.indexOf('+');
      return { n: at < 0 ? x : x.slice(0, at), of: at < 0 ? null : x.slice(at) };
    });
    class ApiClass {
      constructor(line) {
        const a = line.indexOf('|');
        const b = line.indexOf('|', a + 1);
        Object.assign(this, nameParts(line.slice(0, a)));
        this.kind = line[a + 1];
        this.abstract = line[a + 2] === 'A' || this.kind === 'i';
        this.dep = line[b - 1] === '!';
        this.rest = line.slice(b + 1);
      }
      get parts() { return (this.parts_ ??= this.rest.split('|')); }
      get vars() { return (this.vars_ ??= readVars(this.parts[0])); }
      get sup() { return (this.sup_ ??= this.parts[1].split(';').filter(Boolean).map(readType)); }
      get mem() {
        return (this.mem_ ??= this.parts[2].split(';').filter(Boolean).map((s) => {
          const [, flags, n, vars, params, type] = /^([.!-]*)(\w+)(<.*?>(?=\())?(?:\((.*)\))?:(.*)$/.exec(s);
          return { n, k: params === undefined ? 'f' : n === 'new' ? 'new' : 'm', st: flags.includes('.'),
            acc: flags.includes('-') ? 'protected' : 'public', dep: flags.includes('!'),
            many: !!params?.endsWith('...'), vars: vars ? readVars(vars) : [],
            params: params === undefined ? null : cut(params).map(readType), type: type ? readType(type) : null };
        }));
      }
    }
    function addApi(text) {
      for (const line of text.split('\n')) {
        if (!line) continue;
        const c = new ApiClass(line);
        list.push(c);
        if (!byFqn.has(c.fqn)) put(c);
      }
    }
    if (apiText) addApi(apiText);

    // ---- classes read from source ----

    // Type at toks[i]: { end, toks } or null.
    function typeAt(toks, i, end) {
      let k = i;
      if (!toks[k]?.w || (RESERVED.has(toks[k].v) && toks[k].v !== 'var')) return null;
      k++;
      if (k < end && toks[k].v === '<') { const e = angleEnd(toks, k, end); if (e < 0) return null; k = e + 1; }
      while (k + 1 < end && toks[k].v === '.' && isName(toks[k + 1])) {
        k += 2;
        if (k < end && toks[k].v === '<') { const e = angleEnd(toks, k, end); if (e < 0) return null; k = e + 1; }
      }
      if (toks[k]?.v === '@' && toks[k + 2]?.v === '[') k += 2; // int @Nullable []
      while (k + 1 < end && toks[k].v === '[' && toks[k + 1].v === ']') k += 2;
      if (k < end && toks[k].v === '...') k++;
      return { end: k, toks: toks.slice(i, k) };
    }

    function scan(text, path) {
      const toks = lex(text);
      const file = { path, text, pkg: '', imports: new Map(), statics: [], wild: [], classes: [] };
      let i = 0;
      const until = (k, v) => { while (k < toks.length && toks[k].v !== v) k++; return k; };
      const said = (a, b) => toks.slice(a, b).map((t) => t.v).join('');
      if (toks[0]?.v === 'package') {
        const e = until(0, ';');
        file.pkg = said(1, e);
        i = e + 1;
      }
      while (toks[i]?.v === 'import') {
        const e = until(i, ';');
        const isStatic = toks[i + 1]?.v === 'static';
        const name = said(i + (isStatic ? 2 : 1), e);
        if (isStatic) file.statics.push(name);
        else if (name.endsWith('.*')) file.wild.push(name.slice(0, -2));
        else file.imports.set(name.split('.').pop(), name);
        i = e + 1;
      }
      members(null, i, toks.length);
      return file;

      function typeDecl(owner, start, word, brace, end, mods) {
        const name = toks[word + 1]?.v || '';
        const c = { ...nameParts((owner ? owner.fqn : file.pkg) + (owner || file.pkg ? '.' : '') + name), file, owner,
          kind: { class: 'c', interface: 'i', enum: 'e', record: 'r', '@': 'a' }[toks[word].v], own: true,
          acc: ['public', 'protected', 'private'].find((m) => mods.has(m)) || (owner?.kind === 'i' ? 'public' : ''),
          abstract: mods.has('abstract') || toks[word].v === 'interface',
          from: toks[start].a, to: toks[Math.min(end, toks.length - 1)].b, raw: { vars: [], sup: [] }, list: [] };
        if (toks[word - 1]?.v === '@') c.kind = 'a';
        let k = word + 2;
        if (toks[k]?.v === '<') {
          const e = angleEnd(toks, k);
          c.raw.vars = split(toks.slice(k + 1, e));
          k = e + 1;
        }
        if (toks[k]?.v === '(') { // record components
          const e = closer(toks, k);
          const parts = parameters(toks.slice(k + 1, e));
          for (const p of parts) {
            c.list.push({ n: p.n, k: 'm', st: false, acc: 'public', src: { params: [], type: p.type }, from: 0, to: 0 });
            c.list.push({ n: p.n, k: 'f', st: false, acc: 'private', src: { type: p.type }, from: 0, to: 0 });
          }
          c.list.push({ n: 'new', k: 'new', st: false, acc: 'public', src: { params: parts }, from: 0, to: 0 });
          k = e + 1;
        }
        const heads = toks.slice(k, brace).filter((t) => t.v !== '{');
        const flat = [];
        for (const t of heads) flat.push(/^(extends|implements|permits)$/.test(t.v) ? { ...t, v: ',', w: false } : t);
        c.raw.sup = split(flat).filter((x) => x.length);
        (owner ? owner.list : file.classes).push(owner ? { n: name, k: 'c', cls: c, st: true, acc: c.acc } : c);
        members(c, brace + 1, end);
      }

      function parameters(ts) {
        return split(ts).map((p) => {
          while (p[0] && (p[0].v === '@' || p[0].v === 'final')) {
            if (p[0].v === 'final') { p = p.slice(1); continue; }
            p = p.slice(2);
            if (p[0]?.v === '(') p = p.slice(closer(p, 0) + 1);
          }
          const t = typeAt(p, 0, p.length);
          return t && { type: t.toks, n: p[t.end]?.v, many: t.toks.at(-1).v === '...' };
        }).filter(Boolean);
      }

      // Members of a class body, or the classes of a file.
      function members(c, from, to) {
        let k = from;
        if (c?.kind === 'e') {
          while (k < to && toks[k].v !== ';') {
            if (toks[k].v === '@') { k += 2; if (toks[k]?.v === '(') k = closer(toks, k, to) + 1; continue; }
            if (toks[k].w) {
              c.list.push({ n: toks[k].v, k: 'f', st: true, acc: 'public', self: true, from: toks[k].a, to: toks[k].b });
            }
            k++;
            while (k < to && !/^[,;]$/.test(toks[k].v)) k = OPEN[toks[k].v] ? closer(toks, k, to) + 1 : k + 1;
            if (toks[k]?.v === ',') k++;
          }
          k++;
        }
        while (k < to) {
          const start = k;
          const mods = new Set();
          let dep = false;
          for (; k < to; k++) {
            if (toks[k].v === '@' && toks[k + 1]?.v !== 'interface') {
              dep ||= toks[k + 1]?.v === 'Deprecated';
              k++;
              while (toks[k + 1]?.v === '.') k += 2;
              if (toks[k + 1]?.v === '(') k = closer(toks, k + 1, to);
            } else if (MODIFIERS.has(toks[k].v) || toks[k].v === ';') mods.add(toks[k].v);
            else break;
          }
          if (k >= to) return;
          const word = toks[k].v === '@' ? k + 1 : k;
          if (/^(class|interface|enum)$/.test(toks[word].v) ||
            (toks[word].v === 'record' && isName(toks[word + 1]) && /^[(<]$/.test(toks[word + 2]?.v))) {
            const brace = until(word, '{');
            const end = closer(toks, brace, to);
            typeDecl(c, start, word, brace, end, mods);
            k = end + 1;
            continue;
          }
          if (toks[k].v === '{') { // initialiser
            const end = closer(toks, k, to);
            c?.list.push({ n: '', k: 'init', st: mods.has('static'), src: { params: [] }, from: toks[start].a, to: toks[Math.min(end, toks.length - 1)].b });
            k = end + 1;
            continue;
          }
          const m = { st: mods.has('static'), dep, from: toks[start].a, src: {},
            acc: ['public', 'protected', 'private'].find((x) => mods.has(x)) || (c?.kind === 'i' ? 'public' : '') };
          if (toks[k].v === '<') {
            const e = angleEnd(toks, k, to);
            if (e > 0) { m.src.vars = split(toks.slice(k + 1, e)); k = e + 1; }
          }
          const make = toks[k].w && toks[k + 1]?.v === '(';
          const t = make ? null : typeAt(toks, k, to);
          const at = make ? k : t?.end;
          if (at === undefined || !toks[at]?.w) { // not understood: next ; or body
            while (k < to && toks[k].v !== ';' && toks[k].v !== '{') k++;
            k = (toks[k]?.v === '{' ? closer(toks, k, to) : k) + 1;
            continue;
          }
          m.n = make ? 'new' : toks[at].v;
          m.src.type = t?.toks;
          if (toks[at + 1]?.v === '(') {
            const e = closer(toks, at + 1, to);
            m.k = make ? 'new' : 'm';
            m.src.params = parameters(toks.slice(at + 2, e));
            m.many = !!m.src.params.at(-1)?.many;
            k = e + 1;
            while (k < to && toks[k].v !== ';' && toks[k].v !== '{') k++;
            if (toks[k]?.v === '{') k = closer(toks, k, to);
          } else {
            m.k = 'f';
            if (c?.kind === 'i') m.st = true;
            k = at + 1;
            const names = [m.n];
            m.init = [k + 1];
            while (k < to && toks[k].v !== ';') {
              if (OPEN[toks[k].v]) { k = closer(toks, k, to) + 1; continue; }
              if (toks[k].v === ',' && isName(toks[k + 1]) && /^[=,;]$/.test(toks[k + 2]?.v)) names.push(toks[k + 1].v);
              k++;
            }
            for (const n of names.slice(1)) c?.list.push({ ...m, n, to: toks[Math.min(k, toks.length - 1)].b });
          }
          m.to = toks[Math.min(k, toks.length - 1)].b;
          c?.list.push(m);
          k++;
        }
      }
    }

    // Gives scanned classes the same face as those of java-api.js.
    function dress(c) {
      const memo = (name, make) => Object.defineProperty(c, name, { configurable: true, get() {
        const value = make();
        Object.defineProperty(c, name, { value, configurable: true });
        return value;
      } });
      const here = { file: c.file, cls: c, vars: new Set(c.raw.vars.map((v) => v[0]?.v)) };
      memo('vars', () => c.raw.vars.map((v) => ({ n: v[0]?.v,
        bound: v[1]?.v !== 'extends' ? null
          // Of A & B only A is known; loose says that there is more.
          : { ...typeOf(v.slice(2), here), loose: v.some((t) => t.v === '&') } })));
      memo('sup', () => [...c.raw.sup.map((s) => typeOf(s, { ...here, cls: c.owner })).filter(Boolean),
        ...(c.kind === 'e' ? [{ ...lib('java.lang.Enum'), a: [plainType(c.name, c)] }] : [])]);
      memo('mem', () => c.list.filter((m) => m.k !== 'c' && m.k !== 'init').map((m) => {
        const at = { ...here, vars: new Set([...here.vars, ...(m.src?.vars || []).map((v) => v[0]?.v)]) };
        return { n: m.n, k: m.k, st: m.st, acc: m.acc, dep: m.dep, many: m.many, own: true,
          vars: (m.src?.vars || []).map((v) => ({ n: v[0]?.v })),
          params: m.src?.params ? m.src.params.map((p) => typeOf(p.type, at)) : null,
          names: m.src?.params?.map((p) => p.n),
          type: m.self ? plainType(c.name, c) : m.src?.type ? typeOf(m.src.type, at) : null };
      }).concat(c.kind !== 'e' ? [] : [['values', [], 1], ['valueOf', [lib('java.lang.String')], 0]].map(([n, params, d]) => (
        { n, k: 'm', st: true, acc: 'public', vars: [], params, type: { ...plainType(c.name, c), d } }))));
      for (const m of c.list) if (m.k === 'c') dress(m.cls);
    }
    const files = new Map(); // path -> scanned file
    const eachClass = function* (list) {
      for (const c of list) {
        yield c;
        yield* eachClass(c.list.filter((m) => m.k === 'c').map((m) => m.cls));
      }
    };
    // Source of a repo class; text null takes it away.
    function setSource(path, text) {
      const old = files.get(path);
      if (old?.text === text) return old;
      if (old) for (const c of eachClass(old.classes)) drop(c);
      files.delete(path);
      if (text === null) return null;
      const file = scan(text, path);
      if (!old) for (const [w] of text.matchAll(/[A-Za-z_]\w{2,}/g)) used.set(w, (used.get(w) || 0) + 1);
      files.set(path, file);
      for (const c of eachClass(file.classes)) {
        const lib = byFqn.get(c.fqn);
        if (lib) drop(lib);
        put(c);
      }
      file.classes.forEach(dress);
      return file;
    }

    // ---- names to classes ----

    function nested(c, name, seen = new Set()) {
      if (!c || seen.has(c)) return null;
      seen.add(c);
      const own = byFqn.get(c.fqn + '.' + name);
      if (own) return own;
      for (const s of c.sup) { const n = nested(s?.c, name, seen); if (n) return n; }
      return null;
    }
    function classNamed(path, here) {
      const parts = path.split('.');
      const first = parts[0];
      let c = null;
      for (let o = here.cls; o && !c; o = o.owner) c = o.name === first ? o : byFqn.get(o.fqn + '.' + first) || (o === here.cls ? nested(o, first) : null);
      const { file } = here;
      c ||= file && (byFqn.get(file.imports.get(first)) || byFqn.get((file.pkg ? file.pkg + '.' : '') + first));
      c ||= byFqn.get('java.lang.' + first);
      for (const w of c ? [] : file?.wild || []) c ||= byFqn.get(w + '.' + first);
      if (!c) {
        if (/^[a-z]/.test(first) && parts.length > 1) return byFqn.get(path) || null;
        // Without an import a single class of that name is likely meant.
        const all = (bySimple.get(first) || []).filter((x) => x.path === first);
        if (all.length !== 1 || file?.imports.has(first)) return null;
        c = all[0];
      }
      for (const p of parts.slice(1)) c = nested(c, p);
      return c;
    }
    function typeOf(toks, here) {
      if (!toks?.length) return null;
      let i = 0;
      if (toks[0].v === '?') {
        if (!/^(extends|super)$/.test(toks[1]?.v)) return null;
        i = 2;
      }
      while (toks[i]?.v === '@') i += 2;
      let name = '';
      let a = [];
      while (i < toks.length && (toks[i].w || toks[i].v === '.' || toks[i].v === '<')) {
        if (toks[i].v === '<') {
          const e = angleEnd(toks, i);
          if (e < 0) break;
          a = split(toks.slice(i + 1, e)).map((x) => typeOf(x, here));
          i = e + 1;
        } else if (toks[i].w && /^(extends|super)$/.test(toks[i].v)) break;
        else name += toks[i++].v;
      }
      let d = 0;
      for (; i < toks.length; i++) if (toks[i].v === '[' || toks[i].v === '...') d++;
      if (here.vars?.has(name)) return { c: null, n: name, a: [], d, v: true };
      if (PRIMITIVES.has(name) || !name) return { ...plainType(name), d };
      const c = classNamed(name, here);
      // A.B where B comes from a supertype of A: A may have a B that is not listed.
      const loose = name.includes('.') && !!c && !c.fqn.endsWith(name);
      return { c, n: c ? c.name : name.split('.').pop(), a, d, loose };
    }

    // ---- members ----

    // Calls see(member, owner, depth, map of type variables) up the supertypes.
    function walk(type, see) {
      const seen = new Set();
      const go = (t, depth) => {
        if (!t?.c || seen.has(t.c)) return;
        seen.add(t.c);
        const map = {};
        t.c.vars.forEach((v, i) => { map[v.n] = t.a[i] ?? bound(t.c, v); });
        for (const m of t.c.mem) {
          // <T> of a method hides the T of its class.
          const mine = m.vars?.length ? { ...map } : map;
          for (const v of m.vars || []) delete mine[v.n];
          see(m, t.c, depth, mine);
        }
        for (const s of t.c.sup) go(subst(s, map), depth + 1);
      };
      go(type, 0);
      const object = byFqn.get('java.lang.Object');
      if (object) go(plainType('Object', object), 9);
    }
    const bound = (c, v) => v.bound || (v.of ? readType(v.of) : null);
    // A type variable by its bound, for what can be called on it.
    const solid = (t, m) => {
      if (!t?.v) return t;
      const v = m?.vars?.find((x) => x.n === t.n);
      const b = v && bound(null, v);
      return b && !b.v ? { ...b, d: b.d + t.d } : null;
    };
    function upTo(t, fqn) { // t seen as one of its supertypes
      let found = null;
      const seen = new Set();
      const go = (x) => {
        if (!x?.c || found || seen.has(x.c)) return;
        seen.add(x.c);
        if (x.c.fqn === fqn) { found = x; return; }
        const map = {};
        x.c.vars.forEach((v, i) => { map[v.n] = x.a[i] ?? null; });
        for (const s of x.c.sup) go(subst(s, map));
      };
      go(t);
      return found;
    }

    // ---- types of expressions ----

    const prim = (n) => plainType(n);
    const lib = (fqn) => plainType(fqn.split('.').pop(), byFqn.get(fqn) || null);
    const RANK = ['byte', 'short', 'char', 'int', 'long', 'float', 'double'];
    const BOXED = { __proto__: null, Integer: 'int', Double: 'double', Float: 'float', Long: 'long', Boolean: 'boolean' };

    // Start of the a.b(c)[d] chain that ends before index end.
    function chainStart(toks, end) {
      let i = end - 1;
      for (;;) {
        const t = toks[i];
        if (!t) return -1;
        if (!t.lit && (t.v === ')' || t.v === ']')) {
          const o = opener(toks, i);
          if (o < 0) return -1;
          let p = o - 1;
          if (t.v === ')' && toks[p]?.v === '>') p = angleStart(toks, p) - 1;
          if (t.v === ']' ? !!toks[p] : isName(toks[p]) || /^(this|super)$/.test(toks[p]?.v)) {
            i = p;
            if (t.v === ']') continue;
          } else i = o;
        } else if (t.v === '}' && !t.lit) return -1;
        else if (!t.w && !t.lit) return -1;
        else if (t.w && RESERVED.has(t.v) && !/^(this|super|true|false|null|class)$/.test(t.v)) return -1;
        if (toks[i - 1]?.v === '.' || toks[i - 1]?.v === '::') { i -= 2; continue; }
        return toks[i - 1]?.v === 'new' ? i - 1 : i;
      }
    }

    // scope: { file, cls, st, vars: [{ n, get }], typeVars }
    function evalChain(toks, scope) {
      const here = { file: scope.file, cls: scope.cls, vars: scope.typeVars };
      let i = 0;
      let at = null; // { t, st }
      const t0 = toks[0];
      if (!t0) return null;
      const dims = () => {
        while (toks[i]?.v === '[') { i = closer(toks, i) + 1; at = at?.t?.d ? { t: { ...at.t, d: at.t.d - 1 } } : null; }
      };
      if (t0.lit) {
        at = { t: t0.v[0] === '"' ? lib('java.lang.String') : t0.v[0] === "'" ? prim('char')
          : prim(/^0x/i.test(t0.v) ? 'int' : /f$/i.test(t0.v) ? 'float' : /l$/i.test(t0.v) ? 'long' : /[.dDeE]/.test(t0.v) ? 'double' : 'int') };
        i = 1;
      } else if (t0.v === 'new') {
        const t = typeAt(toks, 1, toks.length);
        if (!t) return null;
        i = t.end;
        at = { t: typeOf(t.toks, here) };
        if (toks[i]?.v === '(') i = closer(toks, i) + 1;
        else while (toks[i]?.v === '[') { i = closer(toks, i) + 1; at.t = at.t && { ...at.t, d: at.t.d + 1 }; }
        if (toks[i]?.v === '{') i = closer(toks, i) + 1;
      } else if (t0.v === '(') {
        const e = closer(toks, 0);
        at = { t: evalExpr(toks.slice(1, e), scope) };
        i = e + 1;
      } else if (t0.v === 'this' || t0.v === 'super') {
        const self = scope.cls && plainType(scope.cls.name, scope.cls);
        at = self && { t: t0.v === 'this' ? self : self.c.sup[0] || lib('java.lang.Object'), me: true };
        i = 1;
      } else if (/^(true|false)$/.test(t0.v)) { at = { t: prim('boolean') }; i = 1; } else if (t0.w && toks[1]?.v === '(') {
        // A method of this class or the ones around it.
        const e = closer(toks, 1);
        for (let c = scope.cls; c && !at; c = c.owner) at = call(plainType(c.name, c), t0.v, split(toks.slice(2, e)), scope);
        i = e + 1;
      } else if (t0.w) {
        const local = scope.vars.find((v) => v.n === t0.v);
        if (local) at = { t: local.get() };
        for (let c = scope.cls; c && !at && !local; c = c.owner) at = field(plainType(c.name, c), t0.v);
        i = 1;
        if (!at && !local) {
          // The longest path that names a class: Outer.Inner, net.x.Name.
          let path = t0.v;
          let k = 1;
          let c = classNamed(path, here);
          while (!c && toks[k]?.v === '.' && toks[k + 1]?.w && /^[a-z]/.test(t0.v)) {
            path += '.' + toks[k + 1].v;
            k += 2;
            c = classNamed(path, here);
          }
          if (!c) return null;
          at = { t: plainType(c.name, c), st: true };
          i = k;
        }
      } else return null;
      dims();
      while (i < toks.length && at) {
        if (toks[i].v !== '.' || !toks[i + 1]?.w) return null;
        const n = toks[i + 1].v;
        i += 2;
        if (n === 'class') { at = { t: { ...lib('java.lang.Class'), a: [at.t] } }; continue; }
        if (n === 'this') { at = { t: at.t }; continue; }
        if (toks[i]?.v === '(') {
          const e = closer(toks, i);
          at = call(at.t, n, split(toks.slice(i + 1, e)), scope);
          i = e + 1;
        } else {
          const inner = at.st && nested(at.t?.c, n);
          at = field(at.t, n) || (inner ? { t: plainType(inner.name, inner), st: true } : null);
        }
        dims();
      }
      return at;
    }
    function field(t, n) {
      if (t?.d) return n === 'length' ? { t: prim('int') } : null;
      let found = null;
      walk(t, (m, c, depth, map) => {
        if (!found && m.k === 'f' && m.n === n) found = { t: subst(m.type, map) };
      });
      return found;
    }
    function methods(t, n) {
      const out = [];
      walk(t, (m, c, depth, map) => { if (m.n === n && m.params) out.push({ m, map }); });
      return out;
    }
    function unify(p, a, map) {
      if (!p || !a) return;
      if (p.v) { if (!(p.n in map) && a.d >= p.d) map[p.n] = { ...a, d: a.d - p.d }; return; }
      if (p.c && a.c && p.a.length) {
        const s = upTo(a, p.c.fqn);
        s?.a.forEach((x, i) => unify(p.a[i], x, map));
      }
    }
    function call(t, n, args, scope) {
      const fit = methods(t, n).filter(({ m }) => m.params.length === args.length || (m.many && args.length >= m.params.length - 1));
      if (!fit.length) return null;
      const types = args.map((a) => (a.some((x) => x.v === '->' || x.v === '::') ? null : evalExpr(a, scope)));
      const near = ({ m }) => m.params.reduce((s, p, i) => s + (p && types[i] && p.n === types[i].n && p.d === types[i].d ? 2 : 0) +
        (types[i]?.c && p?.c && upTo(types[i], p.c.fqn) ? 1 : 0), 0);
      const { m, map } = fit.reduce((a, b) => (near(b) > near(a) ? b : a));
      const own = {};
      m.params.forEach((p, i) => unify(subst(p, map), types[i], own));
      return { t: solid(subst(subst(m.type, map), own), m) };
    }
    function evalExpr(toks, scope) {
      if (!toks.length) return null;
      if (toks[0].v === '(') { // a cast
        const e = closer(toks, 0);
        const t = typeAt(toks, 1, e);
        if (t?.end === e && toks[e + 1] && (toks[e + 1].w || toks[e + 1].lit || toks[e + 1].v === '(')) {
          return typeOf(t.toks, { file: scope.file, cls: scope.cls, vars: scope.typeVars });
        }
      }
      if (chainStart(toks, toks.length) === 0) return evalChain(toks, scope)?.t || null;
      const parts = [[]];
      const ops = [];
      for (let i = 0; i < toks.length; i++) {
        const { v, lit } = toks[i];
        if (!lit && OPEN[v]) { const e = closer(toks, i); parts.at(-1).push(...toks.slice(i, e + 1)); i = e; continue; }
        if (v === '<') { const e = angleEnd(toks, i); if (e > 0 && /^[(.:]/.test(toks[e + 1]?.v || '')) { parts.at(-1).push(...toks.slice(i, e + 1)); i = e; continue; } }
        if (!lit && (v === 'instanceof' || /^([?:+\-*/%!<>&|^~]|&&|\|\||[<>=!]=|->)$/.test(v))) { ops.push(v); parts.push([]); } else parts.at(-1).push(toks[i]);
      }
      if (ops.includes('->')) return null;
      const q = ops.indexOf('?');
      if (q >= 0) return evalExpr(parts[q + 1], scope) || evalExpr(parts.at(-1), scope);
      if (ops.some((o) => /^(&&|\|\||[<>=!]=|[<>!]|instanceof)$/.test(o))) return prim('boolean');
      let best = -1;
      for (const p of parts) {
        const t = p.length && evalExpr(p, scope);
        if (t && t.n === 'String') return t;
        best = Math.max(best, RANK.indexOf(BOXED[t?.n] || t?.n));
      }
      return best < 0 ? null : prim(RANK[Math.max(best, 3)]);
    }

    // Types of the parameters of a lambda, from the method it is passed to.
    function lambdaTypes(toks, start, scope) {
      let commas = 0;
      let i = start - 1;
      for (; i >= 0; i--) {
        const { v, lit } = toks[i];
        if (!lit && CLOSE[v]) { i = opener(toks, i); if (i < 0) return []; continue; }
        if (v === '(') break;
        if (!lit && OPEN[v]) return [];
        if (v === ';') return [];
        if (v === ',') commas++;
      }
      const name = i - 1;
      let found = [];
      if (toks[name]?.v === '>' || !isName(toks[name])) return [];
      if (toks[name - 1]?.v === 'new') return [];
      if (toks[name - 1]?.v === '.') {
        const s = chainStart(toks, name - 1);
        const at = s >= 0 && evalChain(toks.slice(s, name - 1), scope);
        if (at) found = methods(at.t, toks[name].v);
      } else for (let c = scope.cls; c && !found.length; c = c.owner) found = methods(plainType(c.name, c), toks[name].v);
      for (const { m, map } of found) {
        const p = subst(m.params[commas], map);
        if (!p?.c || p.c.kind !== 'i') continue;
        const own = p.c.mem.filter((x) => x.k === 'm' && !x.st);
        if (own.length === 1) {
          const inside = {};
          p.c.vars.forEach((v, k) => { inside[v.n] = p.a[k] ?? null; });
          return own[0].params.map((x) => solid(subst(x, inside), m));
        }
        return p.a.map((x) => solid(x, m));
      }
      return [];
    }

    // ---- what is in scope at the end of toks ----

    function locals(toks, scope) {
      const stack = [[]];
      const here = { file: scope.file, cls: scope.cls, vars: scope.typeVars };
      const all = () => stack.flatMap((s) => s).reverse();
      const heads = []; // names of a for (...) or if (...), for what follows
      const add = (n, get, to = stack.at(-1)) => {
        let t;
        let done = false;
        to.push({ n, get: () => { if (!done) { done = true; t = get(); } return t; } });
      };
      for (let i = 0; i < toks.length; i++) {
        const { v, lit } = toks[i];
        if (lit) continue;
        if (v === '(' || v === '[') {
          heads.push(/^(if|for|while|try|catch|switch)$/.test(toks[i - 1]?.v) ? { word: toks[i - 1].v, from: i } : null);
          stack.push([]);
        } else if (v === '{') {
          stack.push([]);
        } else if (v === '}') { if (stack.length > 1) stack.pop(); } else if (v === ')' || v === ']') {
          if (stack.length < 2) continue;
          const gone = stack.pop();
          const head = heads.pop() ||
            (v === ')' && /^(\{|throws)$/.test(toks[i + 1]?.v) && { from: i }); // of a method
          if (!gone.length) continue;
          if (!head) { stack.at(-1).push(...gone.filter((x) => x.pattern)); continue; }
          while (toks[i + 1]?.v === 'throws' || (!head.word && toks[i + 1] && toks[i + 1].v !== '{')) i++;
          const mine = gone.filter((x) => x.pattern && toks.slice(head.from, i).some((t) => t.v === '!'));
          if (toks[i + 1]?.v === '{') { stack.at(-1).push(...mine); stack.push([...gone]); i++; } else {
            // One statement: until its ; or the end.
            let k = i + 1;
            while (k < toks.length && toks[k].v !== ';') k = OPEN[toks[k].v] ? closer(toks, k) + 1 : k + 1;
            stack.at(-1).push(...(k >= toks.length ? gone : mine));
          }
        } else if (v === '->') {
          const names = [];
          let s = i - 1;
          if (toks[s]?.v === ')') {
            const o = opener(toks, s);
            const parts = split(toks.slice(o + 1, s));
            if (parts.some((p) => p.length > 1)) continue; // typed: found below
            names.push(...parts.map((p) => p[0]?.v));
            s = o;
          } else if (isName(toks[s])) names.push(toks[s].v);
          const seen = { ...scope, vars: all() };
          const before = toks.slice(0, i);
          names.forEach((n, k) => n && add(n, () => {
            const x = lambdaTypes(before, s, seen)[k];
            return x ? { ...x, loose: true } : null; // T may be narrower than what is known here
          }));
        } else if (isName(toks[i]) && i > 0) {
          // Type name, seen from its name.
          const p = toks[i - 1];
          if (!(p.w ? !RESERVED.has(p.v) || p.v === 'var' : /^(>|\]|\.\.\.)$/.test(p.v))) continue;
          const next = toks[i + 1]?.v;
          if (next !== undefined && !/^([=;:,)&?|]|&&|\|\|)$/.test(next)) continue;
          let s = i - 1;
          if (p.v === '...') s--;
          while (toks[s]?.v === ']' && toks[s - 1]?.v === '[') s -= 2;
          if (toks[s]?.v === '>') s = angleStart(toks, s) - 1;
          if (s < 0 || !toks[s].w) continue;
          while (toks[s - 1]?.v === '.' && toks[s - 2]?.w) s -= 2;
          const t = typeAt(toks, s, i);
          if (t?.end !== i) continue;
          const pattern = toks[s - 1]?.v === 'instanceof' || (toks[s - 1]?.v === 'final' && toks[s - 2]?.v === 'instanceof');
          if (next === undefined && !pattern) continue; // being typed
          const seen = { ...scope, vars: all() };
          if (t.toks[0].v === 'var') {
            let e = i + 2;
            for (; e < toks.length && !/^[;)]$/.test(toks[e].v); e++) if (OPEN[toks[e].v]) e = closer(toks, e);
            const init = toks.slice(i + 2, e);
            add(toks[i].v, () => {
              const x = evalExpr(init, seen);
              return next !== ':' ? x : x?.d ? { ...x, d: x.d - 1 } : upTo(x, 'java.lang.Iterable')?.a[0] || null;
            });
          } else add(toks[i].v, () => typeOf(t.toks, here));
          if (pattern) stack.at(-1).at(-1).pattern = true;
          // int a = 1, b, c[];
          const kind = t.toks;
          for (let k = i + 1; !pattern && k < toks.length && !/^[;)]$/.test(toks[k].v); k++) {
            if (OPEN[toks[k].v]) { k = closer(toks, k); continue; }
            if (toks[k].v === ',' && isName(toks[k + 1]) && /^[=,;]$/.test(toks[k + 2]?.v || ';')) add(toks[k + 1].v, () => typeOf(kind, here));
          }
        }
      }
      return all();
    }

    // ---- candidates ----

    // How well a name fits what was typed: 0 best, -1 not at all.
    function fit(name, typed) {
      if (!typed) return 0;
      if (name.startsWith(typed)) return 0;
      const [a, b] = [name.toLowerCase(), typed.toLowerCase()];
      if (a.startsWith(b)) return 1;
      // Humps: GSM, gameSM; also words of A_CONSTANT.
      const humps = /[a-z]/.test(name) ? name.split(/(?=[A-Z])|_/) : name.split('_');
      const go = (h, at) => {
        if (at === b.length) return true;
        if (h >= humps.length) return false;
        const w = humps[h].toLowerCase();
        for (let n = 1; n <= w.length && w[n - 1] === b[at + n - 1]; n++) if (go(h + 1, at + n)) return true;
        return h > 0 && go(h + 1, at);
      };
      if (go(0, 0)) return 2;
      return b.length > 2 && a.includes(b) ? 4 : -1;
    }

    // Name suggestions for a variable of a type.
    function namesFor(toks, here) {
      const t = typeOf(toks, here);
      if (!t?.n || t.n === 'var') return [];
      if (PRIMITIVES.has(t.n)) return ({ int: ['count', 'index', 'amount'], float: ['amount', 'scale'], double: ['x', 'y', 'z', 'amount'], boolean: ['active', 'enabled'], long: ['time', 'seed'] })[t.n] || [];
      const many = t.d > 0 || (t.a.length === 1 && t.a[0] && /^(List|Set|Collection|Iterable|Stream|ArrayList)$/.test(t.n));
      const base = (many && t.a[0]?.n) || t.n;
      const parts = base.replace(/^I(?=[A-Z][a-z])/, '').split(/(?<=[a-z\d])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])/);
      const out = parts.map((_, i) => parts.slice(i).join('')).map((s) => {
        const low = /^[A-Z]+$/.test(s) ? s.toLowerCase() : s.replace(/^[A-Z]+(?=[A-Z][a-z])|^[A-Z]/, (x) => x.toLowerCase());
        return many ? (/[^aeiou]y$/.test(low) ? low.slice(0, -1) + 'ies' : /(s|x|ch)$/.test(low) ? low + 'es' : low + 's') : low;
      });
      const known = { ServerPlayer: 'player', ServerLevel: 'level', BlockPos: 'pos', BlockState: 'state', ItemStack: 'stack' }[base];
      return [...new Set([...(known && !many ? [known] : []), ...out])].filter((n) => !RESERVED.has(n) && !PRIMITIVES.has(n));
    }

    // How a class is written here, and the import that needs.
    function write(c, here) {
      for (let o = here.cls; o; o = o.owner) if (c.owner === o || c === o) return { text: c.name };
      const { file } = here;
      const first = c.path.split('.')[0];
      const got = file?.imports.get(first);
      const exact = file?.imports.get(c.name);
      if (exact === c.fqn) return { text: c.name };
      const mine = byFqn.get((file?.pkg ? file.pkg + '.' : '') + first);
      if (got === c.top || (!got && (c.pkg === file?.pkg || c.pkg === 'java.lang' && !mine || file?.wild.includes(c.pkg)))) return { text: c.path };
      if (got || mine || first === here.cls?.name) return { text: c.fqn };
      return { text: c.path, imp: c.top };
    }

    /*
     * at: { text: code of the class with the field as it was, start: where the
     * field starts in it, input, caret, mode }
     * mode: code | type (modifiers, types, new names) | head | import
     * -> { from, items } with items { n, kind, sig, type, note, text, back, imp }
     */
    function complete(at) {
      const before = at.input.slice(0, at.caret);
      const word = /[\w$]*$/.exec(before)[0];
      const from = at.caret - word.length;
      const none = { from, items: [] };
      if (/^\d/.test(word)) return none;
      const file = at.text ? setSource(at.path || '(open)', at.text) : null;
      const ahead = file && [...eachClass(file.classes)].filter((c) => c.from <= at.start && at.start <= c.to);
      const cls = ahead?.at(-1) || (at.mode === 'head' ? null : file?.classes[0]) || null;
      const m = cls?.list.find((x) => x.k !== 'c' && x.from <= at.start && at.start <= x.to);
      const typeVars = new Set();
      for (let c = cls; c; c = c.owner) for (const v of c.raw.vars) typeVars.add(v[0]?.v);
      for (const v of m?.src?.vars || []) typeVars.add(v[0]?.v);
      const here = { file, cls, vars: typeVars };
      const line = lex(before.slice(0, from));
      const open = before.slice(0, from).replace(TOKEN, (x, comment, lit) => (lit && /^["']/.test(lit) ? '' : x));
      if (/["']/.test(open) || /\/\//.test(open)) return none; // inside a text
      const prev = line.at(-1);
      const items = [];
      const add = (item, tier, extra = 0) => {
        const f = fit(item.n, word);
        if (f < 0) return;
        // What the repo uses often comes first.
        const often = Math.min(28, 4 * Math.log2(1 + (used.get(item.n) || 0)));
        items.push({ ...item, order: f * 100 + tier * 10 + extra + (item.dep ? 60 : 0) - often });
      };

      if (at.mode === 'import') {
        if (!word && prev?.v !== '.') return none;
        const start = /[\w$.]*$/.exec(before)[0];
        for (const c of byFqn.values()) {
          if (c.path !== c.name) continue;
          const f = start.includes('.') ? (c.fqn.startsWith(start) ? 0 : -1) : fit(c.name, start);
          if (f >= 0) items.push({ ...face(c), text: c.fqn, order: f * 100 + (c.own ? 0 : 10) + c.fqn.length / 100 });
        }
        return done(items, at.caret - start.length);
      }

      let body = [];
      if (m && at.mode === 'code') body = lex(at.text.slice(m.from, at.start), m.from);
      const toks = [...body, ...line];
      const scope = { file, cls, typeVars, vars: [], st: !!m?.st };
      if (at.mode === 'code') scope.vars = locals(toks, scope);

      // After a dot: members.
      if (prev?.v === '.' || prev?.v === '::') {
        const s = chainStart(line, line.length - 1);
        if (s < 0) return none;
        const chain = line.slice(line[s].v === 'new' && !line.slice(s).some((t) => t.v === '(') ? s + 1 : s, -1);
        const it = evalChain(chain, scope);
        if (!it) {
          // The start of a full name.
          const start = chain.map((t) => t.v).join('') + '.';
          if (/^[a-z][\w.]*$/.test(start)) {
            const next = new Set();
            for (const c of byFqn.values()) if (c.fqn.startsWith(start)) next.add(c.fqn.slice(start.length).split('.')[0]);
            for (const n of next) add({ n, kind: /^[A-Z]/.test(n) ? 'c' : 'p', text: n }, 1);
          }
          return done(items, from);
        }
        const ref = prev.v === '::';
        const tops = (c) => { while (c?.owner) c = c.owner; return c; };
        const kin = !!it.me || (!!cls && !!it.t?.c && !!upTo(plainType(cls.name, cls), it.t.c.fqn));
        const seen = new Set();
        const see = (x, c, depth, map) => {
          if (it.st && c.fqn === 'java.lang.Enum') return;
          if (x.k === 'new' || (it.st && !x.st && !ref) || (!it.st && x.st && !x.own) || (!it.st && x.st && it.t.c?.kind === 'e')) return;
          if (x.acc === 'private' && tops(c) !== tops(cls)) return;
          if (x.acc === 'protected' && !kin && c.pkg !== file?.pkg) return;
          if (x.acc === '' && c.pkg !== file?.pkg) return;
          if (ref && x.k !== 'm') return;
          const item = member(x, map, ref);
          const key = item.n + (item.sig || '');
          if (seen.has(key)) return;
          seen.add(key);
          add(item, Math.min(depth, 5) + (depth === 9 ? 4 : 0), x.k === 'f' ? 0 : 1);
        };
        if (it.t?.d) add({ n: 'length', kind: 'f', type: 'int', text: 'length' }, 0);
        else walk(it.t, see);
        if (it.st) {
          add({ n: 'class', kind: 'k', text: 'class' }, 6);
          for (const c of byFqn.values()) {
            if (it.t.c && c.fqn.startsWith(it.t.c.fqn + '.') && !c.fqn.slice(it.t.c.fqn.length + 1).includes('.')) add({ ...face(c), text: c.name }, 2);
          }
        }
        if (ref) add({ n: 'new', kind: 'k', text: 'new' }, 6);
        return done(items, from);
      }

      // After a type: the name of what is declared.
      if (prev && at.mode !== 'head') {
        let s = line.length - 1;
        if (line[s].v === '...') s--;
        while (line[s]?.v === ']' && line[s - 1]?.v === '[') s -= 2;
        if (line[s]?.v === '>') s = angleStart(line, s) - 1;
        const lead = line[s];
        const typed = lead?.w && (/^[A-Z]/.test(lead.v) || PRIMITIVES.has(lead.v)) && lead.v !== 'void' && !/^[A-Z][A-Z\d_]+$/.test(lead.v);
        if (typed) {
          if (at.mode === 'mods') return none;
          const used = new Set(scope.vars.map((v) => v.n));
          namesFor(line.slice(s), here).forEach((n, i) => { if (!used.has(n)) add({ n, kind: 'v', text: n }, 0, i); });
          return done(items, from);
        }
      }

      const making = prev?.v === 'new';
      const ann = at.mode === 'ann' && !line.length;
      const typeOnly = making || ann || at.mode === 'type' || at.mode === 'mods' || at.mode === 'head' ||
        /^(instanceof|extends|implements|throws|catch)$/.test(prev?.v);
      if (at.mode === 'ann' && line.length) { // its own values
        const c = classNamed(line[0].v, here);
        if (/^[(,]$/.test(prev?.v)) for (const x of c?.mem || []) if (x.k === 'm' && !x.st) add({ n: x.n, kind: 'f', type: show(x.type), text: x.n + ' = ' }, 0);
      }
      if (!typeOnly) {
        const seen = new Set();
        scope.vars.forEach((v, i) => {
          if (seen.has(v.n)) return;
          seen.add(v.n);
          if (fit(v.n, word) >= 0) add({ n: v.n, kind: 'v', type: show(v.get()).replace(/^\?$/, ''), text: v.n }, 0, Math.min(i, 9));
        });
        let fixed = !!m?.st;
        for (let c = cls; c; c = c.owner) {
          const mine = new Set();
          walk(plainType(c.name, c), (x, o, depth, map) => {
            if (x.k === 'new' || (fixed && !x.st) || (x.acc === 'private' && o !== c)) return;
            if (x.k === 'f' && seen.has(x.n)) return;
            if (!x.acc && o.pkg !== file.pkg) return;
            const item = member(x, map);
            const key = item.n + (item.sig || '');
            if (mine.has(key)) return;
            mine.add(key);
            add(item, depth === 9 ? 6 : depth ? 2 : 1, Math.min(depth, 8));
          });
          fixed = fixed || c.kind !== 'c' || !!c.owner;
        }
        for (const s of file?.statics || []) {
          const cut = s.lastIndexOf('.');
          const c = byFqn.get(s.slice(0, cut));
          const n = s.slice(cut + 1);
          for (const x of c?.mem || []) if (x.st && x.k !== 'new' && (n === '*' || x.n === n)) add(member(x, {}), 2);
        }
      }
      const keys = ann || making || at.mode === 'ann' ? [] : at.mode === 'head' ? IN_HEAD
        : at.mode === 'type' ? ['final', 'int', 'float', 'double', 'boolean', 'long', 'static', 'private', 'public'] : at.mode === 'mods' ? IN_TYPE
          : typeOnly ? [] : IN_CODE;
      for (const k of keys) add({ n: k, kind: 'k', text: k + (/^(true|false|null|this|super|int|double|float|boolean|long|void)$/.test(k) ? '' : ' ') }, 1, 5);
      for (const v of typeVars) if (v) add({ n: v, kind: 't', text: v }, 1);
      if (word) {
        for (const same of bySimple.values()) {
          if (!same.length || fit(same[0].name, word) < 0) continue;
          for (const c of same) {
            if (ann ? c.kind !== 'a' : c.kind === 'a') continue;
            if (making && c.abstract && c.kind !== 'i' || making && c.kind === 'e') continue;
            if (c.acc === 'private' && !(cls && c.top === cls.top)) continue;
            if (/^(extends|implements)$/.test(prev?.v) && /[er]/.test(c.kind)) continue;
            const w = write(c, here);
            const item = { ...face(c), ...w };
            if (making) {
              item.text += c.vars.length ? '<>' : '';
              const makers = c.mem.filter((x) => x.k === 'new' && (x.acc === 'public' || c.pkg === file?.pkg));
              item.text += '()';
              if (!(makers.length && makers.every((x) => !x.params.length)) && (makers.length || !c.own)) item.back = 1;
              item.dep ||= makers.length > 0 && makers.every((x) => x.dep);
              if (makers.length) item.sig = '(' + makers[0].params.map(show).join(', ') + ')' + (makers.length > 1 ? ' +' + (makers.length - 1) : '');
            } else if (ann && c.mem.some((x) => x.k === 'm' && x.n === 'value')) { item.text += '()'; item.back = 1; }
            const near = !w.imp && w.text !== c.fqn ? 3 : c.own ? 4 : /^(net\.minecraft\.(world|core|network\.chat|server\.level|resources|sounds)|java\.util$|net\.minecraftforge\.(event|registries|eventbus))/.test(c.pkg) ? 5 : 6;
            add(item, near, (c.path === c.name ? 0 : 2) + (c.name === word ? -30 : 0) + (making && c.kind === 'i' ? 15 : 0));
          }
        }
      }
      return done(items, from);

      function done(all, start) {
        all.sort((a, b) => a.order - b.order || a.n.length - b.n.length || (a.n < b.n ? -1 : a.n > b.n ? 1 : 0));
        return { from: start, items: all.slice(0, 80), word };
      }
      function face(c) { return { n: c.name, kind: c.kind, note: c.fqn.slice(0, -c.name.length - 1), dep: c.dep, text: c.name }; }
      function member(x, map, ref) {
        const type = show(subst(x.type, map));
        if (x.k === 'f') return { n: x.n, kind: 'f', st: x.st, type, dep: x.dep, text: x.n };
        const ps = x.params.map((p, i) => {
          const s = show(subst(p, map) || p);
          return (x.many && i === x.params.length - 1 ? s.replace(/\[\]$/, '...') : s) + (x.names?.[i] ? ' ' + x.names[i] : '');
        });
        const called = ref || /^\s*\(/.test(at.input.slice(at.caret));
        return { n: x.n, kind: 'm', st: x.st, sig: '(' + ps.join(', ') + ')', type, dep: x.dep,
          text: x.n + (called ? '' : '()'), back: !called && ps.length ? 1 : 0 };
      }
    }

    // ---- problems ----

    // All supertypes known, so a name that is not found is really not there.
    function whole(c, seen = new Set()) {
      if (!c || seen.has(c)) return !!c;
      seen.add(c);
      if (c.raw && c.raw.sup.length > c.sup.length - (c.kind === 'e' ? 1 : 0)) return false;
      return c.sup.every((t) => whole(t?.c, seen));
    }
    const near = (word, names) => { // the likely intended name
      let best = null;
      let least = word.length > 4 ? 3 : 2;
      for (const n of names) {
        if (Math.abs(n.length - word.length) >= least || n === word) continue;
        let row = [...Array(n.length + 1).keys()];
        for (let i = 1; i <= word.length; i++) {
          const next = [i];
          for (let j = 1; j <= n.length; j++) {
            next[j] = Math.min(next[j - 1] + 1, row[j] + 1,
              row[j - 1] + (word[i - 1].toLowerCase() === n[j - 1].toLowerCase() ? 0 : 1));
          }
          row = next;
        }
        if (row[n.length] < least) { least = row[n.length]; best = n; }
      }
      return best;
    };

    const PAIRS = { __proto__: null, ')': '(', ']': '[', '}': '{' };
    function brackets(text, toks) {
      const open = [];
      for (const t of toks) {
        if (t.lit) continue;
        if (OPEN[t.v]) open.push(t);
        else if (PAIRS[t.v]) {
          const o = open.pop();
          if (!o) return [{ a: t.a, b: t.b, level: 'error', text: "'" + t.v + "' closes nothing" }];
          if (o.v !== PAIRS[t.v]) return [{ a: o.a, b: o.b, level: 'error', text: "'" + o.v + "' has no closing '" + OPEN[o.v] + "'" }];
        } else if (/^["']$/.test(t.v)) return [{ a: t.a, b: t.b, level: 'error', text: 'The text is not closed: ' + t.v + ' is missing' }];
      }
      const o = open.pop();
      return o ? [{ a: o.a, b: o.b, level: 'error', text: "'" + o.v + "' has no closing '" + OPEN[o.v] + "'" }] : [];
    }

    /*
     * What is wrong in a class, like IntelliJ says it. It only reports what it
     * is sure of; javac has the last word.
     * events: simple names of Forge events. said(word): other classes that
     * write this word. -> [{ a, b, level: error | warning | weak, text, fix }]
     */
    function check(path, text, { events = new Set(), said = () => false } = {}) {
      const all = lex(text);
      const broken = brackets(text, all);
      if (broken.length) return broken;
      const file = setSource(path, text);
      const out = [];
      const seen = new Set();
      const say = (t, level, msg, fix) => {
        if (seen.has(t.a + msg)) return;
        seen.add(t.a + msg);
        out.push({ a: t.a, b: t.b, level, text: msg, fix });
      };
      const strictly = (name, here) => { // without the guess of classNamed
        const c = classNamed(name, here);
        if (!c) return null;
        return write(c, here).imp && !c.fqn.startsWith(name) && !file.imports.has(name) &&
          !nestedHere(c, here) ? null : c;
      };
      const nestedHere = (c, here) => {
        for (let o = here.cls; o; o = o.owner) if (o.name === c.name || nested(o, c.name) === c) return true;
        return false;
      };
      const openEnded = file.wild.some((w) => ![...byFqn.keys()].some((k) => k.startsWith(w + '.')));
      const missing = (t, here) => {
        if (file.imports.has(t.v)) return; // of a library that is not in the list
        const found = (bySimple.get(t.v) || []).filter((c) => c.path === c.name && c.kind !== 'p');
        const like = found.length ? null : near(t.v, [...file.imports.keys(), ...file.classes.map((c) => c.name)]);
        say(t, 'error', "Cannot resolve symbol '" + t.v + "'",
          found.length ? { imports: found.sort((x, y) => (y.own ? 1 : 0) - (x.own ? 1 : 0) || x.fqn.length - y.fqn.length).slice(0, 4).map((c) => c.fqn) }
            : like ? { from: t.v, to: like } : undefined);
      };
      const count = new Map();
      for (const t of all) if (t.w) count.set(t.v, (count.get(t.v) || 0) + 1);
      const comments = (text.match(/\/\*[^]*?\*\/|\/\/[^\n]*/g) || []).join(' ');

      // Imports nobody uses.
      const head = all.findIndex((t) => /^(class|interface|enum|record|@)$/.test(t.v));
      for (let i = 0; i < head; i++) {
        if (all[i].v !== 'import' || all[i + 1]?.v === 'static') continue;
        let e = i;
        while (e < head && all[e].v !== ';') e++;
        const last = all[e - 1];
        if (last?.w && count.get(last.v) === all.slice(0, head).filter((t) => t.v === last.v).length &&
          !new RegExp('\\b' + last.v + '\\b').test(comments)) {
          say({ a: all[i].a, b: all[e].b }, 'weak', 'Unused import: ' + last.v, { drop: true });
        }
        i = e;
      }

      for (const c of eachClass(file.classes)) {
        const typeVars = new Set();
        for (let o = c; o; o = o.owner) for (const v of o.raw.vars) typeVars.add(v[0]?.v);
        const here = { file, cls: c, vars: typeVars };
        const top = all.filter((t) => t.a >= c.from && t.a < c.to);
        const brace = top.findIndex((t, i) => t.v === '{' && !top.slice(0, i).some((x, k) => x.v === '(' && closer(top, k) > i));
        const lead = top.slice(0, brace);
        const nameAt = lead.findIndex((t, i) => t.v === c.name && /^(class|interface|enum|record)$/.test(lead[i - 1]?.v));
        const name = lead[nameAt] || top[0];
        const notes = annotationsOf(lead);
        lead.forEach((t, i) => {
          if ((i > nameAt || notes.some((n) => i > n.i + 1 && i <= n.end)) && isName(t) && /^[A-Z]/.test(t.v) && lead[i - 1].v !== '.' && !typeVars.has(t.v) &&
            !(c.kind === 'r' && lead[i - 1].w) && !openEnded && !strictly(t.v, here)) missing(t, here);
        });
        for (const n of notes) if (/^[A-Z]/.test(n.name) && !strictly(n.t.v, here) && !openEnded) missing(n.t, here);
        const listens = notes.some((n) => n.name.endsWith('EventBusSubscriber'));
        const byHand = new RegExp('\\.\\s*register\\(\\s*(this\\b|new\\s+' + c.name + '\\b|' + c.name + '\\s*\\.\\s*class)').test(text) ||
          said(new RegExp('\\.\\s*register\\(\\s*(new\\s+)?' + c.name + '\\b'));
        const mixin = notes.some((n) => n.name === 'Mixin');
        let asksMixin = null;

        for (const m of c.list) {
          if (m.k === 'c' || !m.to || m.self) continue;
          const toks = all.filter((t) => t.a >= m.from && t.a < m.to);
          const mine = annotationsOf(toks);
          const is = (n) => mine.find((x) => x.name.split('.').pop() === n);
          const vars = new Set([...typeVars, ...(m.src?.vars || []).map((v) => v[0]?.v)]);
          const word = toks.find((t, i) => (m.k === 'new' ? t.v === c.name : t.v === m.n) && !mine.some((x) => i >= x.i && i <= x.end)) || toks[0];
          if (is('Shadow') || is('Inject') || is('Redirect') || is('ModifyArg') || is('ModifyReturnValue') || is('ModifyExpressionValue') || is('WrapOperation') || is('Accessor') || is('Invoker')) asksMixin ||= word;

          // Listening to Forge.
          if (m.k === 'm') {
            const ps = m.src.params;
            const kind = ps.length === 1 && ps[0].type.map((t) => t.v).join('').replace(/<.*/, '');
            const isEvent = kind && events.has(kind);
            const used = (count.get(m.n) || 0) > c.list.filter((x) => x.n === m.n).length;
            if (is('SubscribeEvent')) {
              if (ps.length !== 1) say(word, 'error', "'" + m.n + "' must take the event and nothing else, or the game stops while loading");
              else if (!listens && !byHand) {
                say(word, 'warning', "'" + m.n + "' is never called: the class has no @Mod.EventBusSubscriber",
                  { ann: 'Mod.EventBusSubscriber(modid = Susu609Mod.MODID)', on: 'class', imports: ['net.minecraftforge.fml.common.Mod', 'net.susu609.the8dungeon.Susu609Mod'] });
              } else if (listens && !m.st && !byHand) say(word, 'warning', "'" + m.n + "' is never called: an event method here must be static", { static: true });
            } else if (isEvent && !used && m.acc !== 'private' && !is('Override') &&
              !said(new RegExp('\\b' + c.name + '\\s*(\\.|::)\\s*' + m.n + '\\b'))) {
              say(word, 'warning', "'" + m.n + "' is never called: @SubscribeEvent is missing",
                { ann: 'SubscribeEvent', on: 'member', imports: ['net.minecraftforge.eventbus.api.SubscribeEvent'] });
            }
            // Overriding.
            if (!m.st && m.acc !== 'private') {
              const up = overridden(c, m);
              if (up && !is('Override') && !mixin) say(word, 'weak', "'" + m.n + "' overrides the one of " + up.name + ' without @Override', { ann: 'Override', on: 'member' });
              if (!up && is('Override') && whole(c) && c.kind !== 'r' && !mixin) say(word, 'error', "'" + m.n + "' has @Override but overrides nothing");
            }
          }
          // Never used in this class, and nobody else can.
          if (m.acc === 'private' && !mine.length && /^[mf]$/.test(m.k) && count.get(m.n) === c.list.filter((x) => x.n === m.n).length &&
            !/^(serialVersionUID|readResolve)$/.test(m.n)) {
            say(word, 'weak', "Private " + (m.k === 'm' ? 'method' : 'field') + " '" + m.n + "' is never used");
          }
          names(c, m, toks, mine, { file, cls: c, vars }, is);
        }
        if (asksMixin && !mixin) {
          say(name, 'error', "'" + c.name + "' has mixin methods but no @Mixin: the game stops while loading");
        }
      }
      return out.sort((x, y) => x.a - y.a);

      function annotationsOf(toks) {
        const list = [];
        let depth = 0;
        for (let i = 0; i < toks.length; i++) {
          if (toks[i].v === '@' && isName(toks[i + 1]) && !depth) {
            let e = i + 1;
            while (toks[e + 1]?.v === '.') e += 2;
            const name = toks.slice(i + 1, e + 1).map((t) => t.v).join('');
            if (toks[e + 1]?.v === '(') e = closer(toks, e + 1);
            list.push({ name, t: toks[i + 1], i, end: e });
            i = e;
          } else if (toks[i].v === '{') depth++;
          else if (toks[i].v === '}') depth--;
        }
        return list;
      }

      function overridden(c, m) {
        const mine = c.mem.find((x) => x.n === m.n && x.params?.length === m.src.params.length);
        let found = null;
        walk(plainType(c.name, c), (x, o, depth, map) => {
          if (found || o === c || x.k !== 'm' || x.st || x.n !== m.n || x.acc === 'private' || x.params.length !== m.src.params.length) return;
          // A different known type is another method.
          if (mine && x.params.some((p, i) => {
            const [u, v] = [subst(p, map), m.src.params[i] && mineType(c, m, i)];
            return u && v && !u.v && !v.v && (u.n !== v.n || u.d !== v.d);
          })) return;
          found = o;
        });
        return found;
      }
      function mineType(c, m, i) {
        const vars = new Set([...c.raw.vars, ...(m.src.vars || [])].map((v) => v[0]?.v));
        return typeOf(m.src.params[i].type, { file, cls: c, vars });
      }

      // Every name of one member.
      function names(c, m, toks, notes, here, is) {
        const inNote = (i) => notes.some((n) => i > n.i && i <= n.end);
        const locals_ = new Map();
        // From the start of the member, as while typing there.
        const scopeAt = (i) => {
          if (!locals_.has(i)) {
            const scope = { file, cls: c, typeVars: here.vars, vars: [] };
            scope.vars = locals(toks.slice(0, i), scope);
            locals_.set(i, scope);
          }
          return locals_.get(i);
        };
        // Bodies of anonymous classes: they have names of their own.
        const inner = [];
        const declared = new Set();
        toks.forEach((t, i) => {
          if (t.v === '{' && toks[i - 1]?.v === ')') {
            const o = opener(toks, i - 1);
            let k = o - 1;
            if (toks[k]?.v === '>') k = angleStart(toks, k) - 1;
            while (toks[k - 1]?.v === '.') k -= 2;
            if (toks[k - 1]?.v === 'new') inner.push([i, closer(toks, i)]);
          }
          if (/^(class|record|enum|interface)$/.test(t.v) && isName(toks[i + 1]) && i > 0 && toks[i - 1].v !== '.') {
            declared.add(toks[i + 1].v);
            const b = toks.findIndex((x, k) => k > i && x.v === '{');
            if (b > 0) inner.push([b, closer(toks, b)]);
            const p = toks[i + 2]?.v === '(' ? i + 2 : -1;
            if (p > 0) inner.push([p, closer(toks, p)]);
          }
        });
        const anonymous = (i) => inner.some(([a, b]) => i > a && i < b);
        const complete = (() => { for (let o = c; o; o = o.owner) if (!whole(o)) return false; return true; })();
        const known = (n, k) => {
          for (let o = c; o; o = o.owner) {
            let hit = false;
            walk(plainType(o.name, o), (x) => { hit ||= x.n === n && (k === 'm' ? x.k === 'm' : x.k === 'f'); });
            if (hit) return true;
          }
          return file.statics.some((s) => {
            const cut = s.lastIndexOf('.');
            const from = byFqn.get(s.slice(0, cut));
            return s.endsWith('.' + n) || (s.endsWith('.*') && (!from || from.mem.some((x) => x.n === n)));
          });
        };

        toks.forEach((t, i) => {
          if (!isName(t) || MODIFIERS.has(t.v)) return;
          const prev = toks[i - 1]?.v;
          const next = toks[i + 1]?.v;
          if (prev === '.' || prev === '::') {
            if (anonymous(i) || inNote(i)) return;
            const s = chainStart(toks, i - 1);
            if (s < 0 || toks[s].v === 'new') return;
            const scope = scopeAt(s);
            const it = evalChain(toks.slice(s, i - 1), scope);
            if (!it?.t || (!it.t.c && !it.t.d) || t.v === 'length') return;
            if (it.t.d) { if (next !== '(' && prev === '.') say(t, 'error', "Cannot resolve '" + t.v + "' in " + show(it.t)); return; }
            if (it.t.loose || !whole(it.t.c) || nested(it.t.c, t.v)) return;
            const isCall = next === '(' || prev === '::';
            const has = [];
            const others = new Set();
            walk(it.t, (x) => {
              if (x.k === 'new' || (x.k === 'm') !== isCall) return;
              others.add(x.n);
              if (x.n === t.v) has.push(x);
            });
            if (!has.length) {
              // Members with $ or of the same package are not in the list.
              if (t.v.includes('$') || (!it.t.c.own && it.t.c.pkg === file.pkg)) return;
              const like = near(t.v, others);
              say(t, 'error', 'Cannot resolve ' + (isCall ? 'method' : 'field') + " '" + t.v + "' in '" + show(it.t) + "'", like ? { from: t.v, to: like } : undefined);
              return;
            }
            if (next === '(') {
              const e = closer(toks, i + 1);
              const n = split(toks.slice(i + 2, e)).length;
              const fits = has.filter((x) => x.params.length === n || (x.many && n >= x.params.length - 1));
              if (!fits.length) {
                say(t, 'error', "'" + t.v + "' takes (" + has.slice(0, 3).map((x) => x.params.map(show).join(', ')).join(') or (') + '), not ' + n + (n === 1 ? ' value' : ' values'));
              } else if (fits.every((x) => x.dep)) say(t, 'weak', "'" + t.v + "' is deprecated");
            } else if (has.every((x) => x.dep)) say(t, 'weak', "'" + t.v + "' is deprecated");
            return;
          }
          if (here.vars.has(t.v) || declared.has(t.v)) return;
          if (/^(break|continue)$/.test(prev) || next === '->') return;
          if (inNote(i) && (next === '=' || prev === '@')) {
            if (prev === '@' && /^[A-Z]/.test(t.v) && !openEnded && !strictly(t.v, here)) missing(t, here);
            return;
          }
          if (prev === '@') { if (/^[A-Z]/.test(t.v) && !openEnded && !strictly(t.v, here)) missing(t, here); return; }
          // The name of what is declared here.
          const p = toks[i - 1];
          if (p && toks[i - 2]?.v !== '@' && (p.w ? (!RESERVED.has(p.v) && !MODIFIERS.has(p.v)) || p.v === 'var' : /^(>|\]|\.\.\.)$/.test(p.v)) && next !== '.') return;
          for (let k = i - 1, n = 0; k >= 0 && n < 40 && !/^[;{}]$/.test(toks[k].v) && toks[k].v !== '->'; k--, n++) if (toks[k].v === 'case') return;
          if (next === ':' && /^[;{}]$/.test(prev || '{')) return; // a label
          let o = i - 1;
          while (o >= 0 && (toks[o].w || toks[o].v === ',')) o--;
          if (toks[o]?.v === '(' && toks[closer(toks, o) + 1]?.v === '->') return; // of a lambda
          if (next === '(' && prev !== 'new') {
            if (t.v === c.name || anonymous(i)) return;
            if (!known(t.v, 'm') && complete) {
              const mineToo = new Set();
              for (let q = c; q; q = q.owner) walk(plainType(q.name, q), (x) => { if (x.k === 'm') mineToo.add(x.n); });
              const like = near(t.v, mineToo);
              say(t, 'error', "Cannot resolve method '" + t.v + "' in '" + c.name + "'", like ? { from: t.v, to: like } : undefined);
            }
            return;
          }
          if (next === '::' || next === '.' || /^[A-Z]/.test(t.v) || prev === 'new') {
            if (known(t.v, 'f') || strictly(t.v, here)) {
              const k = classNamed(t.v, here);
              if (prev === 'new' && k && next === '(' && k.mem.some((x) => x.k === 'new')) {
                const n = split(toks.slice(i + 2, closer(toks, i + 1))).length;
                const makers = k.mem.filter((x) => x.k === 'new');
                const fits = makers.filter((x) => x.params.length === n || (x.many && n >= x.params.length - 1));
                if (!fits.length && k.own) say(t, 'error', "new '" + t.v + "' takes (" + makers.slice(0, 3).map((x) => x.params.map(show).join(', ')).join(') or (') + '), not ' + n + (n === 1 ? ' value' : ' values'));
                else if (fits.length && fits.every((x) => x.dep)) {
                  say(t, 'warning', "This constructor of '" + t.v + "' is deprecated" + (k.name === 'ResourceLocation' ? ': use ResourceLocation.fromNamespaceAndPath' : ''));
                }
              }
              return;
            }
            if (/^[a-z]/.test(t.v) && next === '.' && [...byFqn.keys()].some((k) => k.startsWith(t.v + '.'))) return;
          }
          if (scopeAt(i).vars.some((v) => v.n === t.v) || known(t.v, 'f')) return;
          if (prev === ',' && scopeAt(i + 2).vars.some((v) => v.n === t.v)) return; // int a, b;
          if (/^[A-Z]/.test(t.v)) {
            if (file.imports.has(t.v) || openEnded || (anonymous(i) && !(bySimple.get(t.v)?.length))) return;
            missing(t, here);
          } else if (complete && !anonymous(i)) {
            const like = near(t.v, new Set([...scopeAt(i).vars.map((v) => v.n), ...c.list.filter((x) => x.k === 'f').map((x) => x.n)]));
            say(t, 'error', "Cannot resolve symbol '" + t.v + "'", like ? { from: t.v, to: like } : undefined);
          }
        });
      }
    }

    return { addApi, setSource, complete, check, files, get size() { return byFqn.size; } };
  }

  const api = { create };
  if (typeof module !== 'undefined') module.exports = api;
  else root.JavaComplete = api;
})(this);

/*
 * Builds a small index of the mod repo from its files.
 * Input: { "src/main/java/...": text, ... } (paths from the repo root).
 * Used by the Node snapshot script and by the page's "open folder".
 */
(function (root) {
  const JAVA = 'src/main/java/';
  const LANG = 'src/main/resources/assets/susu609/lang/';

  // Paths worth reading; keeps the folder scan small.
  function wanted(path) {
    return (path.startsWith(JAVA) && path.endsWith('.java')) ||
      path === LANG + 'en_us.json' || path === LANG + 'vi_vn.json';
  }

  function handlers(path, text) {
    if (!/@Mod\.EventBusSubscriber/.test(text)) return null;
    const pkg = (text.match(/^package\s+([\w.]+);/m) || [])[1] || '';
    const cls = path.split('/').pop().replace('.java', '');
    const methods = [];
    const re = /@SubscribeEvent[^]*?\bvoid\s+(\w+)\s*\(\s*(?:final\s+)?([\w.]+)/g;
    let m;
    while ((m = re.exec(text))) methods.push({ name: m[1], event: m[2] });
    return { path, package: pkg, class: cls, methods };
  }

  function registry(path, text) {
    const name = path.split('/').pop().replace('.java', '');
    if (!/^Mod\w+Registry$/.test(name)) return null;
    const entries = [];
    const re = /public\s+static\s+final\s+RegistryObject<\s*([\w.<>? ]+?)\s*>\s+(\w+)/g;
    let m;
    while ((m = re.exec(text))) entries.push({ field: m[2], type: m[1] });
    return entries.length ? { class: name, entries } : null;
  }

  function parseLang(text) {
    try { return JSON.parse(text); } catch (e) { return {}; }
  }

  function build(files, meta) {
    const index = {
      version: 1,
      source: meta || {},
      handlers: [],
      registries: [],
      lang: { en_us: {}, vi_vn: {} },
      packages: [],
      javaFiles: [],
    };
    const pkgs = new Set();
    for (const [path, text] of Object.entries(files)) {
      if (path === LANG + 'en_us.json') index.lang.en_us = parseLang(text);
      else if (path === LANG + 'vi_vn.json') index.lang.vi_vn = parseLang(text);
      else if (path.startsWith(JAVA)) {
        index.javaFiles.push(path);
        pkgs.add(path.slice(JAVA.length, path.lastIndexOf('/'))
          .replace(/\//g, '.'));
        const h = handlers(path, text);
        if (h) index.handlers.push(h);
        const r = registry(path, text);
        if (r) index.registries.push(r);
      }
    }
    index.handlers.sort((a, b) => a.class.localeCompare(b.class));
    index.registries.sort((a, b) => a.class.localeCompare(b.class));
    index.packages = [...pkgs].sort();
    index.javaFiles.sort();
    return index;
  }

  const api = { wanted, build, JAVA, LANG };
  if (typeof module !== 'undefined') module.exports = api;
  else root.RepoIndex = api;
})(this);

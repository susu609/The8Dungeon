#!/usr/bin/env node
/*
 * The class templates of the Blockly tool, for the command line:
 *   node template.js list
 *   node template.js new <Kind> <ClassName> [package] [option=value ...]
 *   node template.js check <File.java> ...
 * "new" prints the class and what to add in other files; it writes nothing.
 * "check" reads classes the way the tool does. See docs/agents/code-templates.md.
 */
const fs = require('fs');
const { KINDS, MOD } = require('./templates.js');
const Parse = require('./java-parse.js');

const EVENT_MAX = 20; // statements; nine in ten of the mod are below
const FUNCTION_MAX = 30;

// The page builds this one from its event blocks.
const eventText = (name, pkg, o) => {
  const type = o.event || 'net.minecraftforge.event.entity.living.LivingDeathEvent';
  const at = type.search(/\.[A-Z]/) + 1; // Outer.Inner is imported by Outer
  const path = type.slice(at);
  const imports = [type.slice(0, at) + path.split('.')[0], MOD + '.Susu609Mod',
    'net.minecraftforge.eventbus.api.SubscribeEvent', 'net.minecraftforge.fml.common.Mod'].sort();
  const method = 'on' + path.split('.').pop().replace(/Event$/, '');
  return `package ${pkg};

${imports.map((i) => 'import ' + i + ';').join('\n')}

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class ${name} {

    private ${name}() {
    }

    @SubscribeEvent
    public static void ${method}(${path} event) {
        // Check who and where, return early, then call a function.
    }
}
`;
};

function list() {
  for (const [id, k] of Object.entries(KINDS)) {
    const options = id === 'Event' ? ['event=<full name>'] : (k.fields || []).map(([f, , d]) =>
      f + '=' + (typeof d === 'object' ? Object.keys(d).join('|') : d));
    console.log(id.padEnd(11), (MOD + (k.pkg ? '.' + k.pkg : '')).padEnd(48), k.hint, options.join(' '));
  }
}

function create([id, name, ...rest]) {
  const k = KINDS[id];
  if (!k || !/^[A-Z]\w*$/.test(name || '')) throw new Error('Use: new <Kind> <ClassName> [package] [option=value ...]; see list');
  const o = Object.fromEntries((k.fields || []).map(([f, , d]) => [f, typeof d === 'object' ? Object.keys(d)[0] : d]));
  let pkg = MOD + (k.pkg ? '.' + k.pkg : '');
  for (const r of rest) {
    const at = r.indexOf('=');
    if (at < 0) pkg = r.startsWith(MOD) ? r : MOD + '.' + r;
    else o[r.slice(0, at)] = r.slice(at + 1);
  }
  if (k.rule && !k.rule[0].test(name)) throw new Error(k.rule[1]);
  const wrong = k.check?.(o);
  if (wrong) throw new Error(wrong);
  console.log('// src/main/java/' + (pkg + '.' + name).replace(/\./g, '/') + '.java\n');
  console.log(k.text ? k.text(name, pkg, o) : eventText(name, pkg, o));
  k.steps(name, pkg, o).forEach((s, i) => {
    console.log(`// Step ${i + 1}: ${s.file}. ${s.note || ''}`);
    for (const x of s.imports || []) console.log('import ' + x + ';');
    console.log(s.code + '\n');
  });
}

// Problems of one class: [method or '', text].
function problems(source) {
  const out = [];
  let top;
  try { top = Parse.parse(source); } catch (e) { return [['', 'The tool cannot read it: ' + e.message]]; }
  // Tests read best top to bottom, and only developers see their text.
  const isTest = /\.gametest$/.test(top.fields.PACKAGE || '');
  const chain = (b) => { const all = []; for (; b; b = b.next?.block) all.push(b); return all; };
  const inside = (b) => Object.values(b.inputs || {}).flatMap((i) => chain(i.block));
  const count = (b) => inside(b).reduce((n, x) => n + (x.type === 'java_stmt') + count(x), 0);
  // Annotations are blocks; older versions of java-parse.js keep them as text.
  const notes = (b) => [b, ...chain(b.inputs?.ANN?.block)].map((x) => x.fields?.ANN || '');
  // An object can also be registered by hand; then its methods are not static.
  const byHand = /EVENT_BUS\s*\.register\(\s*(this|new)\b/.test(source);
  const visit = (owner) => {
    const listens = notes(owner).some((a) => /EventBusSubscriber/.test(a));
    for (const m of inside(owner)) {
      if (m.type === 'java_member' && /^(event|function)$/.test(m.extraState.k)) {
        const { NAME, MODS = '', PARAMS = '' } = m.fields;
        const n = count(m);
        const isEvent = m.extraState.k === 'event';
        if (!isTest && n > (isEvent ? EVENT_MAX : FUNCTION_MAX)) out.push([NAME, `${n} statements: move parts into functions`]);
        if (isEvent && listens && !/\bstatic\b/.test(MODS)) out.push([NAME, 'must be static, or Forge never calls it']);
        if (isEvent && !listens && !byHand) out.push([NAME, 'has @SubscribeEvent, but its class has no @Mod.EventBusSubscriber']);
        if (isEvent && !/^(final )?[\w.<> ?]+ \w+$/.test(PARAMS)) out.push([NAME, 'must take the event and nothing else']);
      }
      if (m.extraState?.m || /^(class|interface|enum|record)$/.test(m.extraState?.k)) visit(m);
    }
  };
  visit(top);
  const code = source.replace(/\/\/[^\n]*|\/\*[^]*?\*\//g, ' ');
  if (/new\s+ResourceLocation\s*\(/.test(code)) out.push(['', 'use ResourceLocation.fromNamespaceAndPath, not the constructor']);
  if (!isTest && /Component\s*\.literal\(\s*"[^"]*\p{L}{3}/u.test(code)) out.push(['', 'text for the player goes through Component.translatable and both lang files']);
  return out;
}

function check(files) {
  let bad = 0;
  for (const f of files) {
    for (const [where, text] of problems(fs.readFileSync(f, 'utf8'))) {
      bad++;
      console.log(f + (where ? ' ' + where : '') + ': ' + text);
    }
  }
  console.log(files.length + ' file(s), ' + bad + ' to look at');
}

const [command, ...args] = process.argv.slice(2);
try {
  ({ list, new: () => create(args), check: () => check(args) }[command] || (() => {
    throw new Error('Commands: list, new, check');
  }))();
} catch (e) {
  console.error(e.message);
  process.exitCode = 1;
}

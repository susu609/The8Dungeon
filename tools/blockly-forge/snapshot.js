// node snapshot.js <repo> <ref> <out.json>
// Writes the repo index for one git ref (files read with git, not disk), and
// the Java sources next to it as repo-sources.json.
const { execFileSync } = require('child_process');
const fs = require('fs');
const RepoIndex = require('./repo-index.js');

const [repo, ref, out] = process.argv.slice(2);
const git = (...a) => execFileSync('git', ['-C', repo, ...a],
  { encoding: 'utf8', maxBuffer: 64 << 20 });

const commit = git('rev-parse', ref).trim();
const date = git('show', '-s', '--format=%cI', commit).trim();
const files = {};
for (const p of git('ls-tree', '-r', '--name-only', commit).split('\n')) {
  if (p && RepoIndex.wanted(p)) files[p] = git('show', commit + ':' + p);
}
const index = RepoIndex.build(files, {
  kind: 'snapshot', repo: 'susu609/The8Dungeon', ref, commit, date,
});
fs.writeFileSync(out, JSON.stringify(index));
const java = Object.fromEntries(Object.entries(files).filter(([p]) => p.endsWith('.java')));
fs.writeFileSync(require('path').join(require('path').dirname(out), 'repo-sources.json'),
  JSON.stringify({ commit, files: java }));
console.log(commit.slice(0, 7), index.handlers.length, 'handlers',
  index.registries.length, 'registries',
  Object.keys(index.lang.en_us).length, 'en keys');

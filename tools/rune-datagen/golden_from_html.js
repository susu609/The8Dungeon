const { chromium } = require('playwright');
const crypto = require('crypto');
(async () => {
  const html = process.argv[2], out = process.argv[3];
  const b = await chromium.launch(); const p = await b.newPage();
  p.on('pageerror', e => console.error('PAGEERR', e.message));
  await p.goto('file://' + html);
  const res = await p.evaluate(() => {
    const out = [];
    const snap = (key, ok) => {
      if (!ok) { out.push({ key, ok: false }); return; }
      out.push({ key, ok: true, core: [...current.core].sort((a,b)=>a-b), aura: [...current.au].sort((a,b)=>a-b),
        variant: chosenVariant, arch: current.arch, marks: current.marks, skipped: current.skipped, quality: current.quality,
        letters: letters(), clipped: current.clipped, transforms: transforms.map(t=>({...t})), seed: $('seed').value, layout: $('layout').value });
    };
    for (const id of Object.keys(STARTERS)) { $('semanticPreset').value = id; const p = STARTERS[id]; $('semanticEffect').value = p[1]; $('semanticMode').value = p[2]; snap('preset:' + id, generateSemantic()); }
    for (const e of Object.keys(EFFECTS)) for (const m of Object.keys(MODES)) {
      $('semanticPreset').value = 'custom'; $('semanticEffect').value = e; $('semanticMode').value = m;
      snap('custom:' + e + ':' + m, generateSemantic());
    }
    return out;
  });
  for (const r of res) if (r.ok) { r.auraHash = crypto.createHash('sha1').update(r.aura.join(',')).digest('hex'); r.auraCount = r.aura.length; delete r.aura; }
  require('fs').writeFileSync(out, JSON.stringify(res));
  console.log(res.length, res.filter(r=>!r.ok).length, 'failed');
  await b.close();
})();

'use strict';
// Dibuja pantallas de SIEGE en PNG sin Java ni Minecraft.
//   node render.js <siege.js> <glifos.json> <salida/> [caso ...]
// Un caso es "Pantalla@AnchoxAlto[@accion,accion...]", con acciones:
//   click:x:y  move:x:y  key:n[:mods]  type:texto  scroll:x:y:delta  b:TEXTO (pulsa el boton)  wait:ms
const fs = require('fs'), np = require('path');
const { createCanvas, loadImage } = require(process.env.CANVAS || '@napi-rs/canvas');
const rt = require('./minecraft.js');
const { mc, cfg, clock, Gfx, GLYPH, TEX, R, D, missing, errors, $new, $str, List } = rt;
const root = np.resolve(__dirname, '../..'); cfg.resources = np.join(root, 'src/main/resources');
const S = 2;

const HAND = { // Glifos fuera de ascii.png: anchos de nonlatin_european y unifont
  '—': [9, [0, 0, 0, 0, 0, 255]], '–': [7, [0, 0, 0, 0, 0, 63]], '−': [6, [0, 0, 0, 0, 0, 31]], '…': [8, [0, 0, 0, 0, 0, 0, 0, 0, 73]], '↑': [6, [0, 0, 4, 14, 21, 4, 4, 4, 4]], '↓': [6, [0, 0, 4, 4, 4, 4, 21, 14, 4]],
  '←': [9, [0, 0, 0, 4, 2, 255, 2, 4]], '→': [9, [0, 0, 0, 32, 64, 255, 64, 32]], '↗': [8, [0, 0, 0, 62, 48, 40, 36, 2, 1]], '★': [9, [0, 0, 8, 8, 127, 62, 28, 54, 34]], '☆': [9, [0, 0, 8, 20, 119, 34, 20, 42, 54]], '’': [3, [0, 0, 3, 2, 1]], '”': [6, [0, 0, 27, 18, 9]],
  '◀': [7, [0, 0, 32, 56, 62, 63, 62, 56, 32]], '▶': [7, [0, 0, 1, 7, 31, 63, 31, 7, 1]], '•': [4, [0, 0, 0, 0, 3, 3, 3]], '●': [7, [0, 0, 0, 30, 63, 63, 63, 63, 30]]
};
const mk = {
  SiegeKnowledgeFileScreen: h => { const l = R.SiegeKnowledgeRegistry.entries(); return [h, l.get(mc.pick ?? 0)]; },
  SiegeRaceVariantsScreen: h => [h, ['subhuman', 'saiyan', 'ghoul'][mc.pick ?? 0]], IntelPortraitScreen: h => { const p = $new(R.IntelScreenV3, [h], null); return [h, R.IntelCatalog.files().get(0)]; },
  SiegeGuideImageScreen: h => { const e = R.SiegeGuideData._ENTRIES.a.find(x => x._images.size() > 1) || R.SiegeGuideData._ENTRIES.a.find(x => x._images.size()); return [h, e.images(), 0]; }, SiegeTitleScreen: () => []
};
const open = n => { mc._screen = null; mc.keyNav = false; const h = n === 'SiegeTitleScreen' ? null : $new(R.SiegeTitleScreen, [], null); if (h) h.start(mc, mc.w, mc.h); mc.home = () => $new(R.SiegeTitleScreen, [], null); const s = rt.NATIVE[n] ? $new(rt.NATIVE[n], n === 'ConfirmScreen' ? mc.ask ? [() => {}, ...mc.ask] : [() => {}, rt.Component.literal('¿Quitar esta pista de la biblioteca?'), rt.Component.literal('«Third Justice — versión larga del puesto norte» deja de sonar en el menú. El archivo sigue en la carpeta de música y se puede volver a agregar cuando haga falta.')] : [h], null) : $new(R[n], mk[n] ? mk[n](h) : [h], null); mc._screen = h; mc.setScreen(s); };
const frame = () => {
  const s = mc._screen, cv = createCanvas(mc.w * S, mc.h * S), x = cv.getContext('2d'); x.scale(S, S); x.imageSmoothingEnabled = true; x.fillStyle = '#222'; x.fillRect(0, 0, mc.w, mc.h);
  const g = new Gfx(x, mc.w, mc.h); s.tip = null; const o = { getScreen: () => s, getGuiGraphics: () => g }; rt.ev('beforeRender', o); s.render(g, mc.mx, mc.my, 0);
  if (s.tip) { g.tip = [s.tip[0].a.map(q => q.s), s.tip[1], s.tip[2]]; } rt.ev('afterRender', o); let bg = 0xf0100010, edge = 0x505000ff;
  if (g.tip) rt.R.SiegeMenuThemeEvents.tooltip(rt.obj({ setBackgroundStart: c => { bg = c; }, setBackgroundEnd() {}, setBorderStart: c => { edge = c; }, setBorderEnd() {} })); g.paintTip(mc._font, bg, edge);
  if (g.sc.length || g.st.length !== 1) throw new Error('pila de dibujo desequilibrada'); return [cv, g];
};
const say = [];
const act = a => {
  const [k, ...p] = a.split(':'), s = mc._screen, n = p.map(Number);
  if (k === 'click') { mc.mx = n[0]; mc.my = n[1]; mc.keyNav = false; s.mouseClicked(n[0], n[1], n[2] || 0); mc._screen.mouseReleased(n[0], n[1], n[2] || 0); } else if (k === 'move') { mc.mx = n[0]; mc.my = n[1]; }
  else if (k === 'key') { mc.mods = n[1] || 0; s.keyPressed(n[0], 0, n[1] || 0); mc.mods = 0; } else if (k === 'type') for (const c of p.join(':')) s.charTyped(c, 0); else if (k === 'scroll') s.mouseScrolled(n[0], n[1], n[2]);
  else if (k === 'b') { const t = p.join(':'), b = s.children().a.find(w => w._visible && w._message && $str(w._message).includes(t)); if (!b) return say.push(`  sin boton "${t}": ${s.children().a.filter(w => w._message).map(w => $str(w._message)).join(' | ')}`); act(`click:${b._x + (b._width >> 1)}:${b._y + (b._height >> 1)}`); }
  else if (k === 'wait') { clock.ms += n[0]; for (let i = 0; i < 20; i++) mc._screen.tick(); } else if (k === 'pick') mc.pick = n[0]; else if (k === 'res') { mc.w = n[0]; mc.h = n[1]; s.resize(mc, mc.w, mc.h); }
  clock.ms += 120; frame();
};
// Avisa de textos que se salen, se cortan contra una mascara o se pisan entre si.
const lint = g => {
  const out = []; const t = g.texts.filter(q => q.t.trim() && !q.tip);
  t.forEach((q, i) => {
    const c = q.clip || [0, 0, mc.w, mc.h]; if (q.x + q.w <= c[0] || q.x >= c[2] || q.y + q.h <= c[1] || q.y >= c[3]) return;
    if (q.x < c[0] - .5 || q.x + q.w > c[2] + 1.5) out.push(`  corte horizontal "${q.t}" x=${q.x | 0}..${q.x + q.w | 0} limite ${c[0] | 0}..${c[2] | 0} y=${q.y | 0}`);
    if (!q.clip && q.y + q.h > mc.h) out.push(`  fuera por abajo "${q.t}" y=${q.y | 0}`);
    for (const z of t.slice(i + 1)) { const d = z.clip || [0, 0, mc.w, mc.h]; if (z.y + z.h <= d[1] || z.y >= d[3] || z.t === q.t) continue; const ox = Math.min(q.x + q.w, z.x + z.w) - Math.max(q.x, z.x), oy = Math.min(q.y + 7, z.y + 7) - Math.max(q.y, z.y); if (ox > 1 && oy > 2) out.push(`  solape "${q.t}" / "${z.t}" y=${q.y | 0},${z.y | 0} x=${z.x | 0}`); }
  }); return out;
};
process.on('unhandledRejection', e => { console.log((e.js || e).stack, String(e)); process.exit(1); });
(async () => {
  const [src, gl, dir, ...cases] = process.argv.slice(2); fs.mkdirSync(dir, { recursive: true }); Object.assign(GLYPH, JSON.parse(fs.readFileSync(gl)), HAND); GLYPH[' '][0] = 4;
  cfg.config = process.env.SIEGE_CONFIG || np.join(dir, 'config'); fs.mkdirSync(cfg.config, { recursive: true }); cfg.lang = process.env.SIEGE_LANG || 'es_ar';
  const walk = d => fs.readdirSync(d, { withFileTypes: true }).flatMap(e => e.isDirectory() ? walk(np.join(d, e.name)) : [np.join(d, e.name)]); const base = np.join(cfg.resources, 'assets/siege/');
  await Promise.all(walk(base + 'textures').map(async f => { TEX[np.relative(base, f)] = await loadImage(f); }));
  require(np.resolve(src))(rt); R.SiegeConfig.load(); if (process.env.SIEGE_SETUP) require(np.resolve(process.env.SIEGE_SETUP))(rt);
  let bad = 0;
  for (const c of cases) {
    const [n, size, ...a] = c.split('@'); const [w, h] = size.split('x').map(Number); Object.assign(mc, { w, h, mx: -1, my: -1, pick: undefined }); cfg.scale = 2; say.length = 0;
    const tag = `${n}-${size}${a.length ? '-' + a.join('_').replace(/[^\w]+/g, '-').slice(0, 50) : ''}`;
    try { const acts = (a.join('@') || '').split(',').filter(Boolean); acts.filter(x => x.startsWith('pick')).forEach(x => { mc.pick = +x.split(':')[1]; }); open(n); clock.ms += 3000; for (let i = 0; i < 6; i++) { frame(); clock.ms += 200; mc._screen.tick(); } acts.filter(x => !x.startsWith('pick')).forEach(act); for (let i = 0; i < 4; i++) { frame(); clock.ms += 400; }
      const [cv, g] = frame(); fs.writeFileSync(np.join(dir, tag + '.png'), cv.toBuffer('image/png')); const l = lint(g); console.log(`${tag}  [${mc._screen.constructor.$simple}]${l.length ? '' : ' ok'}`); [...say, ...new Set(l)].forEach(q => console.log(q));
    } catch (e) { bad++; console.log(`${tag}  FALLO ${(e.js || e).stack?.split('\n').slice(0, 7).join('\n    ') || e}`); }
  }
  if (missing.size) console.log('sin doble:', [...missing].join(', ')); if (errors.length) console.log('excepciones capturadas:', [...new Set(errors)].join('\n--\n')); process.exitCode = bad ? 1 : 0;
})();

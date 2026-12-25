// Store images for Cable: real app screens (store/raw) in one flowing style. See docs/cable-overdracht.md.
// Run: node store/maak.cjs [size-name]   Needs Playwright with Chromium, and the Inter font.
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const ACC = '#E5252A', INK = '#0F1217';

// kicker, headline (<em> = accent), one-sentence sub, screen, pills, and which part of the screen is enlarged.
const SLIDES = [
  { h: 'Your cable workout,<br><em>set by set</em>', p: 'Pick an exercise, set the load and lift.', s: 'train', fan: ['analytics', 'setup'] },
  { k: 'Smart loads', h: 'Every weight starts<br><em>from your 1RM</em>', p: 'Pick a percentage. Cable works out the kilos.', s: 'setup', crop: 'lifters', at: 'low', pills: ['60% of 1RM'] },
  { k: 'Live set', h: 'Read every rep<br><em>from the floor</em>', p: 'Big numbers for reps and load while you pull.', s: 'live', crop: 'reps', at: 'mid', pills: ['Reps count themselves'] },
  { k: 'Muscle map', h: 'See which muscles<br><em>you trained</em>', p: 'Reps, sets and volume, from this week to all time.', s: 'analytics', crop: 'torso', at: 'round', pills: ['Front and back'] },
  { k: 'Workout builder', h: 'Pick the muscles,<br><em>get the workout</em>', p: 'Choose your muscle groups and the minutes you have.', s: 'plan', crop: 'muscles', from: 'build', at: 'low', pills: ['Ready to lift'] },
  { k: 'Train together', h: 'Up to four lifters,<br><em>one machine</em>', p: 'Sets rotate. Everyone keeps their own loads and history.', s: 'history', crop: 'entry', at: 'low', pills: ['Alex', 'Emma'] },
];
// Parts of the raw screens to enlarge, in app points: x, y, width, height.
const CROPS = {
  iphone: { lifters: [14, 384, 412, 214], reps: [24, 318, 385, 196], torso: [118, 384, 204, 204], muscles: [21, 440, 398, 224], entry: [19, 220, 402, 92] },
  android: { lifters: [14, 384, 384, 214], reps: [24, 270, 356, 196], torso: [108, 360, 196, 196], muscles: [21, 338, 370, 222], entry: [19, 220, 374, 92] },
  ipad: { lifters: [86, 412, 360, 214], reps: [250, 420, 490, 196], torso: [345, 424, 240, 240], muscles: [122, 542, 676, 180], entry: [120, 219, 690, 96] },
};
const RAW = { iphone: [440, 897, 59], android: [412, 800, 0], ipad: [834, 1088, 24] }; // app width, height, status bar
const SIZES = [ // name, source, css width, css height, scale, device frame
  ['iphone-6.9', 'iphone', 440, 956, 3, true], ['iphone-6.3', 'iphone', 402, 874, 3, true], ['iphone-6.5', 'iphone', 428, 926, 3, true],
  ['ipad-13', 'ipad', 1032, 1376, 2, true], ['play-phone', 'android', 360, 640, 3, false],
];
const uri = (f) => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
const mark = (c) => `<svg viewBox="26 30 64 52" fill="none" stroke-width="7" stroke-linecap="round"><path d="M57.31,38.69 A16,16 0 1,0 46,66 L76,66" stroke="${c}"/><circle cx="46" cy="50" r="3.5" fill="${c}"/><path d="M82,56 L82,76" stroke="${ACC}"/></svg>`;

// One long landscape behind all slides; each slide shows its own window, so the cable runs on when you swipe.
const N = SLIDES.length;
const landscape = (i) => {
  const wave = (dy) => { let d = `M-60,${640 + dy}`; for (let k = 0; k < N; k++) { const x = k * 440, up = k % 2 ? 250 : -250; d += ` C${x + 150},${640 + dy} ${x + 70},${640 + dy + up} ${x + 220},${640 + dy + up} S${x + 290},${640 + dy} ${x + 440},${640 + dy}`; } return d; };
  const tint = ['#FFB199', '#FFC9A8', '#F9A8B8', '#FFBFA0', '#F6A6A6', '#FFC4B0'];
  return `<svg class="bg" viewBox="${i * 440} 0 440 956" preserveAspectRatio="none">
    <defs><linearGradient id="g" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="${N * 440}" y2="956"><stop offset="0" stop-color="#FFF1EC"/><stop offset=".35" stop-color="#FFE3DD"/><stop offset=".7" stop-color="#FFECE2"/><stop offset="1" stop-color="#FFDDD9"/></linearGradient>
    ${tint.map((c, k) => `<radialGradient id="r${k}"><stop offset="0" stop-color="${c}" stop-opacity=".75"/><stop offset="1" stop-color="${c}" stop-opacity="0"/></radialGradient>`).join('')}</defs>
    <rect width="${N * 440}" height="956" fill="url(#g)"/>
    ${tint.map((c, k) => `<ellipse cx="${k * 440 + (k % 2 ? 60 : 380)}" cy="${k % 2 ? 760 : 520}" rx="330" ry="330" fill="url(#r${k})"/>`).join('')}
    <path d="${wave(0)}" fill="none" stroke="${ACC}" stroke-opacity=".16" stroke-width="58"/>
    <path d="${wave(0)}" fill="none" stroke="${ACC}" stroke-opacity=".9" stroke-width="7"/>
  </svg>`;
};
const css = (w, h, frame, pad) => { const u = Math.min(w / 440, h / (pad ? 1376 / 1.75 : frame ? 956 : 782)); return `
*{margin:0;box-sizing:border-box}html,body{width:${w}px;height:${h}px;overflow:hidden}
body{--u:${u}px;position:relative;font-family:"Inter",Roboto,sans-serif;color:${INK};text-align:center}
.bg{position:absolute;inset:0;width:100%;height:100%}
header{position:absolute;left:0;right:0;top:calc(${frame ? 50 : 34}*var(--u));padding:0 ${w * 0.05}px}
.k{font-size:calc(13*var(--u));font-weight:800;letter-spacing:.14em;text-transform:uppercase;color:#B81A1F;margin-bottom:calc(9*var(--u))}
.logo{display:flex;justify-content:center;align-items:center;gap:calc(7*var(--u));font:800 calc(27*var(--u))/1 "Inter Display";letter-spacing:-.03em;margin-bottom:calc(12*var(--u))}.logo svg{width:calc(40*var(--u))}
h1{font:900 calc(41*var(--u))/1.06 "Inter Display","Inter";letter-spacing:-.03em}em{font-style:normal;color:${ACC}}
header p{font-size:calc(17*var(--u));font-weight:500;line-height:1.35;color:#46464C;text-wrap:balance;margin-top:calc(11*var(--u))}
.dev{position:absolute;overflow:hidden;background:#fff;box-shadow:0 calc(26*var(--u)) calc(54*var(--u)) calc(-14*var(--u)) rgba(80,10,15,.42)}
.dev.f{border:solid #17181B;box-shadow:0 0 0 1.5px #4A4B50,0 calc(30*var(--u)) calc(60*var(--u)) calc(-12*var(--u)) rgba(80,10,15,.5)}
.dev img{display:block;width:100%}
.bar{position:relative;overflow:hidden;background:#fff}.bar>img{position:absolute;top:0;left:0;transform-origin:0 0;transform:scaleY(400)}
.bar span{position:absolute;font-weight:700;color:#0F1217}.isl{position:absolute;background:#000;border-radius:99px}
.bar svg{position:absolute}
.pop{position:absolute;overflow:hidden;background:#fff;box-shadow:0 calc(16*var(--u)) calc(36*var(--u)) calc(-6*var(--u)) rgba(80,10,15,.38),0 0 0 1px rgba(15,18,23,.05)}
.pop img{position:absolute}
.pill{position:absolute;background:${INK};color:#fff;font-weight:700;font-size:calc(15*var(--u));padding:calc(9*var(--u)) calc(16*var(--u));border-radius:99px;white-space:nowrap;box-shadow:0 calc(8*var(--u)) calc(20*var(--u)) calc(-6*var(--u)) rgba(15,18,23,.5)}
.pill.w{background:#fff;color:${INK}}`; };

const device = (img, src, w, x, y, rot, frame, z = 1, extra = '') => {
  const [rw, rh, sb] = RAW[src], pad = src === 'ipad', b = frame ? w * (pad ? 0.022 : 0.026) : 0, iw = w - 2 * b, q = iw / rw;
  const r = frame ? (pad ? 0.05 : 0.155) * w : 0.07 * w;
  const bar = !frame ? '' : `<div class="bar" style="height:${sb * q}px"><img src="${img}">
    <span style="${pad ? `left:${22 * q}px;top:${5 * q}px;font-size:${12 * q}px` : `left:${50 * q}px;top:${20 * q}px;font-size:${17 * q}px`}">9:41</span>
    ${pad ? '' : `<i class="isl" style="width:${124 * q}px;height:${36 * q}px;left:${(rw - 124) / 2 * q}px;top:${13 * q}px"></i>`}
    <svg viewBox="0 0 78 14" style="${pad ? `right:${20 * q}px;top:${7 * q}px;width:${58 * q}px` : `right:${32 * q}px;top:${23 * q}px;width:${78 * q}px`}"><g fill="#0F1217"><rect x="0" y="8" width="3.4" height="5" rx="1"/><rect x="5" y="5.6" width="3.4" height="7.4" rx="1"/><rect x="10" y="3" width="3.4" height="10" rx="1"/><rect x="15" y="0" width="3.4" height="13" rx="1"/><path d="M33 2.6c2.7 0 5.200 1 7.100 2.800l1.300-1.400A12.300 12.300 0 0 0 33 .7a12.300 12.300 0 0 0-8.400 3.300l1.300 1.400A10.300 10.300 0 0 1 33 2.600zm0 4.300c1.500 0 2.900.6 4 1.500l1.400-1.400A7.900 7.900 0 0 0 33 4.900a7.900 7.900 0 0 0-5.400 2.100L29 8.400a6 6 0 0 1 4-1.500zm0 4c-.8 0-1.500.3-2 .8l2 2 2-2c-.5-.5-1.200-.8-2-.8z"/><rect x="51" y="2" width="19" height="9" rx="2.400"/></g><rect x="49" y="0" width="23" height="13" rx="4" fill="none" stroke="#0F1217" stroke-opacity=".4"/><rect x="73.500" y="4.300" width="1.700" height="4.500" rx=".8" fill="#0F1217" fill-opacity=".45"/></svg></div>`;
  return `<div class="dev ${frame ? 'f' : ''}" style="left:${x}px;top:${y}px;width:${w}px;border-width:${b}px;border-radius:${r}px;transform:rotate(${rot}deg);z-index:${z};${extra}">${bar}<img src="${img}"></div>`;
};
const deviceHeight = (src, w, frame) => { const [rw, rh, sb] = RAW[src], b = frame ? w * (src === 'ipad' ? 0.022 : 0.026) : 0; return (w - 2 * b) / rw * (rh + (frame ? sb : 0)) + 2 * b; };

const slide = (i, src, w, h, frame, raw) => {
  const d = SLIDES[i], pad = src === 'ipad', u = Math.min(w / 440, h / (pad ? 1376 / 1.75 : frame ? 956 : 782));
  const top = (pad ? 238 : frame ? 256 : 212) * u, room = h - top - (frame ? 34 : 24) * u;
  const [rw, rh, sb] = RAW[src];
  let dw = w * (pad ? 0.74 : 0.8); const k = deviceHeight(src, 1000, frame) / 1000; dw = Math.min(dw, room / k);
  const dh = dw * k, x = (w - dw) / 2, y = top + (room - dh) / 2, rot = d.fan ? 0 : (i % 2 ? -2.5 : 2.5) * (pad ? 0.6 : 1);
  let out = '';
  if (d.fan) {
    const s = 0.8, off = (w - dw * s) / 2 - w * (pad ? 0.055 : 0.075);
    out += device(raw(d.fan[0]), src, dw * s, (w - dw * s) / 2 - off, y + dh * 0.1, -6, frame) + device(raw(d.fan[1]), src, dw * s, (w - dw * s) / 2 + off, y + dh * 0.1, 6, frame);
  }
  out += device(raw(d.s), src, dw, x, y, rot, frame, 2);
  if (d.crop) {
    const [cx, cy, cw, ch] = CROPS[src][d.crop], round = d.at === 'round';
    const pw = round ? w * (pad ? 0.34 : 0.5) : Math.min(w * 0.88, (pad ? 1.45 : 1.6) * cw * dw / rw), q = pw / cw, ph = ch * q;
    const low = Math.min(y + dh * 0.62, h - ph - 34 * u);
    const px = round ? w * 0.045 : (w - pw) / 2 + (i % 2 ? -1 : 1) * w * 0.012, py = d.at === 'mid' ? y + dh * 0.36 : round ? y + dh * 0.6 : low;
    out += `<div class="pop" style="z-index:3;left:${px}px;top:${py}px;width:${pw}px;height:${ph}px;border-radius:${round ? '50%' : 20 * u + 'px'};transform:rotate(${round ? 0 : i % 2 ? 1.5 : -1.5}deg);${round ? `border:${5 * u}px solid #fff` : ''}"><img src="${raw(d.from || d.s)}" style="width:${rw * q}px;left:${-cx * q}px;top:${-cy * q}px"></div>`;
    out += d.pills.map((t, n) => `<div class="pill ${n % 2 ? 'w' : ''}" style="z-index:4;${round ? `right:${w * 0.06}px;top:${py + ph * 0.72}px` : `${(i + n) % 2 ? 'left' : 'right'}:${w * 0.07}px;top:${py + ph + (n ? 2 : -14) * u}px`};transform:rotate(${(i + n) % 2 ? -2 : 2}deg)">${t}</div>`).join('');
  }
  return `<style>${css(w, h, frame, pad)}</style>${landscape(i)}<header>${d.k ? `<div class="k">${d.k}</div>` : `<div class="logo">${mark(INK)}Cable</div>`}<h1>${d.h}</h1><p>${d.p}</p></header>${out}`;
};
const feature = (raw) => `<style>${css(1024, 500, false, false)}header{text-align:left;top:112px;left:64px;right:auto;padding:0}.logo{justify-content:flex-start;font-size:40px;margin-bottom:26px;gap:12px}.logo svg{width:62px}h1{font-size:58px}</style>
  <svg class="bg" viewBox="0 0 1024 500"><defs><linearGradient id="g" x2="1" y2="1"><stop offset="0" stop-color="#FFF3EE"/><stop offset="1" stop-color="#FFD5CF"/></linearGradient><radialGradient id="r"><stop offset="0" stop-color="#FF9E8A" stop-opacity=".7"/><stop offset="1" stop-color="#FF9E8A" stop-opacity="0"/></radialGradient></defs><rect width="1024" height="500" fill="url(#g)"/><ellipse cx="800" cy="260" rx="380" ry="340" fill="url(#r)"/>
  <path id="c" d="M-20,440 C260,440 380,470 520,400 S640,90 800,90 S940,260 1050,220" fill="none" stroke="${ACC}" stroke-opacity=".16" stroke-width="54"/><path d="M-20,440 C260,440 380,470 520,400 S640,90 800,90 S940,260 1050,220" fill="none" stroke="${ACC}" stroke-width="6"/></svg>
  <header><div class="logo">${mark(INK)}Cable</div><h1>Your cable<br>workout,<br><em>set by set</em></h1></header>
  ${device(raw('analytics'), 'android', 196, 772, 74, 5, false)}${device(raw('train'), 'android', 216, 600, 42, -4, false, 2)}`;

(async () => {
  const b = await chromium.launch(), only = process.argv[2], bad = [];
  const shot = async (html, w, h, dsf, file, type) => {
    const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: dsf });
    await p.setContent(html); await p.evaluate(() => Promise.all([...document.images].map((i) => i.decode())));
    fs.mkdirSync(path.dirname(file), { recursive: true });
    const png = await p.screenshot({ path: file }); await p.close();
    const ok = png.readUInt32BE(16) === w * dsf && png.readUInt32BE(20) === h * dsf && png[25] === 2; // 2 = RGB without alpha
    console.log(ok ? 'OK  ' : 'FAIL', path.relative(__dirname, file)); if (!ok) bad.push(file);
  };
  const cache = {}, rawOf = (src) => (n) => cache[src + n] ??= uri(path.join(__dirname, 'raw', 'en', src, n + '.png'));
  for (const [name, src, w, h, dsf, frame] of SIZES) {
    if (only && only !== name) continue;
    for (let i = 0; i < N; i++) await shot(slide(i, src, w, h, frame, rawOf(src)), w, h, dsf, path.join(__dirname, 'out', 'en', name, `${i + 1}.png`));
  }
  if (!only || only === 'feature') await shot(feature(rawOf('android')), 1024, 500, 1, path.join(__dirname, 'out', 'en', 'feature-graphic.png'));
  await b.close(); if (bad.length) process.exit(1);
})();

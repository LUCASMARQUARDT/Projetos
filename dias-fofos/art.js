/* Dias Fofos: line art for the coloring pages.
   Every page is an SVG (viewBox 600x800). Shapes are filled white and stroked
   in ink, so later shapes hide earlier ones and every area is a closed region
   the paint bucket can fill. */
(function () {
  'use strict';
  const INK = '#231d27';
  const LW = 4.6;   // main line
  const TW = 3.0;   // detail line
  const VBW = 600, VBH = 800;
  const r2 = n => Math.round(n * 100) / 100;
  let uidN = 0;
  const uid = () => 'c' + (++uidN);

  function G(x, y, s, body, rot, flip) {
    let t = `translate(${r2(x)} ${r2(y)})`;
    if (rot) t += ` rotate(${rot})`;
    if (s !== 1 || flip) t += ` scale(${flip ? -s : s} ${s})`;
    return `<g transform="${t}" stroke-width="${r2(LW / s)}">${body}</g>`;
  }
  const thin = (s = 1) => `stroke-width="${r2(TW / s)}"`;
  const dot = (x, y, rx, ry = rx) => `<ellipse cx="${r2(x)}" cy="${r2(y)}" rx="${rx}" ry="${ry}" fill="${INK}" stroke="none"/>`;
  const mir = b => `<g transform="scale(-1 1)">${b}</g>`;
  const line = (d, s = 1, w) => `<path d="${d}" fill="none"${w ? ` stroke-width="${r2(w / s)}"` : ''}/>`;
  const tline = (d, s = 1) => `<path d="${d}" fill="none" ${thin(s)}/>`;
  function tube(d, w, s = 1) {
    return `<path d="${d}" fill="none" stroke="${INK}" stroke-width="${r2(w + 2 * LW / s)}"/>` +
      `<path d="${d}" fill="none" stroke="#fff" stroke-width="${w}"/>`;
  }
  // shape with a pattern clipped inside it, outline redrawn on top
  function clipped(d, inner, s = 1) {
    const id = uid();
    return `<path d="${d}"/><clipPath id="${id}"><path d="${d}"/></clipPath>` +
      `<g clip-path="url(#${id})">${inner}</g><path d="${d}" fill="none"/>`;
  }
  const FONT = `font-family="'Arial Rounded MT Bold','Nunito','Roboto','Helvetica Neue',Arial,sans-serif" font-weight="900"`;
  function txt(x, y, size, str, sw) {
    return `<text x="${x}" y="${y}" font-size="${size}" text-anchor="middle" ${FONT} stroke-width="${sw || (size > 30 ? 3.6 : 2.4)}" letter-spacing="${size > 30 ? 2 : 1}">${str}</text>`;
  }

  /* ---------- small shapes ---------- */
  function scallopPath(cx, cy, R, n, bulge = 0.3, rot = 0) {
    let d = '';
    for (let i = 0; i <= n; i++) {
      const a = rot + i * 2 * Math.PI / n;
      const x = cx + R * Math.cos(a), y = cy + R * Math.sin(a);
      if (i === 0) { d += `M ${r2(x)} ${r2(y)} `; continue; }
      const am = rot + (i - 0.5) * 2 * Math.PI / n;
      const c = R * (1 + 2 * bulge);
      d += `Q ${r2(cx + c * Math.cos(am))} ${r2(cy + c * Math.sin(am))} ${r2(x)} ${r2(y)} `;
    }
    return d + 'Z';
  }
  function starPath(R, ri) {
    let d = '';
    for (let i = 0; i < 10; i++) {
      const a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 ? ri : R;
      d += (i ? 'L ' : 'M ') + r2(Math.cos(a) * rr) + ' ' + r2(Math.sin(a) * rr) + ' ';
    }
    return d + 'Z';
  }
  const star = (x, y, R, rot = 0) => G(x, y, 1, `<path d="${starPath(R, R * 0.52)}"/>`, rot);
  function sparkle(x, y, r) {
    const k = r * 0.16;
    return `<path d="M ${x} ${y - r} Q ${x + k} ${y - k} ${x + r} ${y} Q ${x + k} ${y + k} ${x} ${y + r} Q ${x - k} ${y + k} ${x - r} ${y} Q ${x - k} ${y - k} ${x} ${y - r} Z"/>`;
  }
  const HEART = 'M 0 12 C -18 0 -22 -10 -15 -16 C -9 -21 -2 -17 0 -11 C 2 -17 9 -21 15 -16 C 22 -10 18 0 0 12 Z';
  const heart = (x, y, s = 1, rot = 0) => G(x, y, s, `<path d="${HEART}"/>`, rot);
  const cloud = (x, y, s = 1, face) => G(x, y, s,
    `<path d="M -48 16 C -66 16 -66 -10 -46 -10 C -46 -30 -20 -36 -10 -20 C -2 -42 34 -40 32 -14 C 52 -18 62 6 48 16 Z"/>` +
    (face ? `<path d="M -16 -2 Q -11 3 -6 -2 M 8 -2 Q 13 3 18 -2 M -5 6 Q 1 11 7 6" fill="none" ${thin(s)}/>` : ''));
  function sun(x, y, r, face = true) {
    let rays = '';
    for (let i = 0; i < 10; i++) {
      const a = i * Math.PI / 5 + 0.3;
      rays += `M ${r2(Math.cos(a) * (r + 9))} ${r2(Math.sin(a) * (r + 9))} L ${r2(Math.cos(a) * (r + 21))} ${r2(Math.sin(a) * (r + 21))} `;
    }
    let b = line(rays) + `<circle r="${r}"/>`;
    if (face) {
      const e = r * 0.32;
      b += dot(-e, -r * 0.08, r * 0.08, r * 0.1) + dot(e, -r * 0.08, r * 0.08, r * 0.1) +
        tline(`M ${-r * 0.2} ${r * 0.22} Q 0 ${r * 0.42} ${r * 0.2} ${r * 0.22}`) +
        `<ellipse cx="${-r * 0.55}" cy="${r * 0.18}" rx="${r * 0.15}" ry="${r * 0.09}" ${thin()}/>` +
        `<ellipse cx="${r * 0.55}" cy="${r * 0.18}" rx="${r * 0.15}" ry="${r * 0.09}" ${thin()}/>`;
    }
    return G(x, y, 1, b);
  }
  function flower(x, y, r = 14, n = 5, rot = 0) {
    let b = '';
    for (let i = 0; i < n; i++) {
      const a = rot + i * 2 * Math.PI / n;
      b += `<circle cx="${r2(Math.cos(a) * r * 0.82)}" cy="${r2(Math.sin(a) * r * 0.82)}" r="${r2(r * 0.6)}"/>`;
    }
    return G(x, y, 1, b + `<circle r="${r2(r * 0.46)}"/>`);
  }
  function leaf(x, y, len, ang) {
    return G(x, y, 1, `<path d="M 0 0 Q ${len * 0.5} ${-len * 0.4} ${len} 0 Q ${len * 0.5} ${len * 0.4} 0 0 Z"/>` +
      tline(`M ${len * 0.15} 0 L ${len * 0.7} 0`), ang);
  }
  function stemFlower(x, y, h, r, n = 5, leaves = 1) {
    let b = tube(`M ${x} ${y} L ${x} ${y - h}`, 5);
    if (leaves) b += leaf(x, y - h * 0.4, 26, -30) + (leaves > 1 ? leaf(x, y - h * 0.62, 22, -150) : '');
    return b + flower(x, y - h, r, n);
  }
  function tulip(x, y, h = 60, s = 1) {
    return G(x, y, s, tube(`M 0 0 L 0 ${-h}`, 5, s) + leaf(0, -h * 0.35, 24, -40) +
      `<path d="M -14 ${-h - 4} C -16 ${-h - 20} -10 ${-h - 30} -8 ${-h - 30} L 0 ${-h - 21} L 8 ${-h - 30} C 10 ${-h - 30} 16 ${-h - 20} 14 ${-h - 4} C 12 ${-h + 8} -12 ${-h + 8} -14 ${-h - 4} Z"/>`);
  }
  function mushroom(x, y, s = 1) {
    return G(x, y, s,
      `<path d="M -11 0 C -13 -12 -9 -22 -8 -26 L 8 -26 C 9 -22 13 -12 11 0 Q 0 4 -11 0 Z"/>` +
      `<path d="M -32 -22 C -32 -54 32 -54 32 -22 Q 0 -13 -32 -22 Z"/>` +
      `<ellipse cx="-15" cy="-34" rx="6" ry="5" ${thin(s)}/><ellipse cx="6" cy="-42" rx="6.5" ry="4.5" ${thin(s)}/><ellipse cx="19" cy="-29" rx="4.5" ry="4" ${thin(s)}/>`);
  }
  function butterfly(x, y, s = 1, rot = 0) {
    const w = `<ellipse cx="-15" cy="-9" rx="15" ry="11" transform="rotate(-25 -15 -9)"/><ellipse cx="-11" cy="9" rx="10" ry="8" transform="rotate(20 -11 9)"/>` +
      `<circle cx="-16" cy="-9" r="4.5" ${thin(s)}/>`;
    return G(x, y, s, w + mir(w) + `<rect x="-3.6" y="-17" width="7.2" height="33" rx="3.6"/>` +
      tline('M -1 -16 Q -6 -27 -11 -29 M 1 -16 Q 6 -27 11 -29', s) + dot(-11, -29, 2.2) + dot(11, -29, 2.2), rot);
  }
  const tuft = (x, y, s = 1) => G(x, y, s, tline('M -9 0 Q -8 -7 -5 -11 M -2 0 Q -1 -9 1 -16 M 5 0 Q 7 -7 10 -10', s));
  function drop(x, y, s = 1) {
    return G(x, y, s, `<path d="M 0 -13 C 6 -3 9 2 9 6 C 9 11 5 14 0 14 C -5 14 -9 11 -9 6 C -9 2 -6 -3 0 -13 Z"/>`);
  }
  function mug(x, y, s = 1, deco = 'heart', marsh = false) {
    let b = tube('M 24 -48 C 46 -48 46 -16 22 -16', 7, s) +
      `<path d="M -27 -60 L 27 -60 L 24 -7 Q 23 0 15 0 L -15 0 Q -23 0 -24 -7 Z"/>` +
      `<ellipse cx="0" cy="-60" rx="27" ry="6"/>`;
    if (marsh) b += `<rect x="-14" y="-70" width="13" height="11" rx="3" transform="rotate(-12 -8 -64)"/><rect x="2" y="-72" width="13" height="11" rx="3" transform="rotate(14 8 -66)"/>`;
    if (deco === 'heart') b += G(0, -30, 0.7 / s * s, `<path d="${HEART}"/>`);
    if (deco === 'stars') b += `<path d="${starPath(9, 4.6)}" transform="translate(-9 -34)" ${thin(s)}/><path d="${starPath(6, 3)}" transform="translate(10 -22)" ${thin(s)}/>`;
    b += tline('M -10 -74 C -18 -86 -2 -94 -10 -108 M 8 -76 C 0 -88 16 -96 8 -110', s);
    return G(x, y, s, b);
  }
  function strawberry(x, y, s = 1, rot = 0) {
    return G(x, y, s,
      `<path d="M 0 17 C -17 6 -17 -12 -9 -14 Q 0 -16 9 -14 C 17 -12 17 6 0 17 Z"/>` +
      `<path d="M -10 -13 L -5 -20 L 0 -15 L 5 -20 L 10 -13 Q 0 -9 -10 -13 Z"/>` +
      dot(-6, -4, 1.4, 2) + dot(5, -5, 1.4, 2) + dot(0, 3, 1.4, 2) + dot(-6, 8, 1.4, 2) + dot(6, 7, 1.4, 2), rot);
  }
  function donut(x, y, s = 1, rot = 0) {
    let d = '';
    const N = 64;
    for (let i = 0; i <= N; i++) {
      const a = i / N * Math.PI * 2;
      const r = 24 + 2.6 * Math.sin(a * 7) + (Math.sin(a * 3 + 1) > 0.6 ? 3.5 : 0);
      d += (i ? 'L ' : 'M ') + r2(Math.cos(a) * r) + ' ' + r2(Math.sin(a) * r) + ' ';
    }
    const spr = [[-14, -8, 30], [8, -16, -20], [16, 4, 60], [-6, 14, -40], [-17, 6, 80], [4, 17, 10], [12, -6, 110]];
    return G(x, y, s, `<circle r="31"/><path d="${d}Z"/>` +
      spr.map(([a, b, c]) => `<rect x="${a - 4}" y="${b - 1.6}" width="8" height="3.2" rx="1.6" fill="${INK}" stroke="none" transform="rotate(${c} ${a} ${b})"/>`).join('') +
      `<circle r="9.5"/>`, rot);
  }
  function cupcake(x, y, s = 1, kitty = false) {
    const wrap = 'M -26 0 L 26 0 L 32 -36 L -32 -36 Z';
    let b = clipped(wrap, tline('M -16 0 L -19 -36 M -5 0 L -6 -36 M 5 0 L 6 -36 M 16 0 L 19 -36', s), s);
    if (kitty) {
      const ear = `<path d="M -32 -58 L -27 -88 L -8 -70 Z"/><path d="M -26 -64 L -24 -78 L -15 -70 Z" ${thin(s)}/>`;
      b += ear + mir(ear);
    }
    b += `<path d="M -36 -34 C -48 -36 -46 -54 -34 -55 C -36 -72 -14 -78 -6 -67 C -2 -83 24 -80 22 -65 C 36 -72 50 -55 37 -48 C 47 -44 44 -33 36 -34 Z"/>`;
    if (kitty) {
      b += dot(-12, -48, 2.8, 3.6) + dot(12, -48, 2.8, 3.6) +
        `<path d="M -3 -42 Q 0 -44 3 -42 Q 1.5 -39 0 -39 Q -1.5 -39 -3 -42 Z" fill="${INK}" stroke="none"/>` +
        tline('M -5 -37 Q -2.5 -34 0 -37 Q 2.5 -34 5 -37', s) +
        `<ellipse cx="-21" cy="-41" rx="5" ry="3" ${thin(s)}/><ellipse cx="21" cy="-41" rx="5" ry="3" ${thin(s)}/>`;
    } else {
      b += tline('M 2 -78 Q 4 -88 12 -92', s) + `<circle cx="2" cy="-78" r="7.5"/>`;
    }
    return G(x, y, s, b);
  }
  function iceCream(x, y, s = 1, scoops = 1, rot = 0) {
    // origin at top of cone
    const L = (t) => [-19 + 19 * t, 52 * t], R = (t) => [19 - 19 * t, 52 * t];
    let hatch = '';
    for (const t of [0, 0.28, 0.56]) {
      const a = L(t), b = R(Math.min(1, t + 0.32)), c = R(t), d = L(Math.min(1, t + 0.32));
      hatch += `M ${r2(a[0])} ${r2(a[1])} L ${r2(b[0])} ${r2(b[1])} M ${r2(c[0])} ${r2(c[1])} L ${r2(d[0])} ${r2(d[1])} `;
    }
    let b = `<path d="M -19 0 L 19 0 L 0 52 Z"/>` + tline(hatch, s);
    const scoop = (yy) => `<path d="M -24 ${yy} C -31 ${yy - 32} 31 ${yy - 32} 24 ${yy} Q 18 ${yy + 8} 12 ${yy + 2} Q 6 ${yy + 11} 0 ${yy + 2} Q -6 ${yy + 9} -12 ${yy + 2} Q -18 ${yy + 8} -24 ${yy} Z"/>`;
    if (scoops > 1) b = scoop(-24) + b;
    b += scoop(0);
    if (scoops > 1) b = `<circle cx="0" cy="-50" r="6.5"/>` + b;
    return G(x, y, s, b, rot);
  }
  function lollipop(x, y, s = 1, rot = 0) {
    let sp = 'M 0 0';
    for (let i = 1; i <= 40; i++) {
      const a = i * 0.42, r = i * 0.55;
      sp += ` L ${r2(Math.cos(a) * r)} ${r2(Math.sin(a) * r)}`;
    }
    return G(x, y, s, tube('M 0 10 L 0 74', 5, s) + `<circle r="27"/>` + tline(sp, s) +
      `<path d="M -10 44 Q -18 36 -16 50 Q -14 58 0 48 Q 14 58 16 50 Q 18 36 10 44 Q 4 48 0 48 Q -4 48 -10 44 Z"/>`, rot);
  }
  function candy(x, y, s = 1, rot = 0) {
    const end = `<path d="M -16 0 L -38 -15 Q -32 0 -38 15 Z"/>`;
    return G(x, y, s, end + mir(end) + clipped('M -21 0 C -21 -14 21 -14 21 0 C 21 14 -21 14 -21 0 Z',
      tline('M -12 -14 L -20 14 M 0 -14 L -8 14 M 12 -14 L 4 14 M 24 -14 L 16 14', s), s), rot);
  }
  function macaron(x, y, s = 1, rot = 0) {
    return G(x, y, s,
      `<path d="M -26 8 C -26 22 26 22 26 8 Z"/>` +
      `<rect x="-24" y="-2" width="48" height="11" rx="5"/>` +
      `<path d="M -27 -2 C -27 -22 27 -22 27 -2 Z"/>` +
      tline('M -24 -4 Q -12 0 0 -4 Q 12 0 24 -4', s), rot);
  }
  function cookie(x, y, s = 1, rot = 0) {
    return G(x, y, s, `<path d="${scallopPath(0, 0, 25, 11, 0.06)}"/>` +
      `<ellipse cx="-9" cy="-8" rx="4.5" ry="3.5" ${thin(s)}/><ellipse cx="8" cy="-10" rx="3.5" ry="3" ${thin(s)}/><ellipse cx="10" cy="7" rx="4.5" ry="3.5" ${thin(s)}/><ellipse cx="-7" cy="10" rx="3.5" ry="3" ${thin(s)}/><ellipse cx="0" cy="-1" rx="3" ry="2.5" ${thin(s)}/>`, rot);
  }
  function cherries(x, y, s = 1, rot = 0) {
    return G(x, y, s, tline('M -12 0 Q -8 -22 2 -36 M 13 4 Q 10 -18 2 -36', s) +
      leaf(2, -36, 22, -20) + `<circle cx="-12" cy="2" r="12"/><circle cx="13" cy="6" r="12"/>`, rot);
  }
  function duck(x, y, s = 1, flip = false) {
    return G(x, y, s,
      `<path d="M -38 -16 Q -30 -6 -24 -8 C -10 -14 26 -14 28 2 C 28 16 12 20 0 20 C -20 20 -30 12 -30 4 Q -36 0 -38 -16 Z"/>` +
      `<path d="M 28 -28 Q 44 -28 42 -21 Q 40 -16 28 -19 Z"/>` +
      `<circle cx="17" cy="-24" r="14"/>` + dot(21, -27, 2.6, 3.2) +
      `<path d="M -14 -2 Q 0 -12 10 -2 Q 0 7 -14 -2 Z" ${thin(s)}/>`, 0, flip);
  }
  function crescent(cx, cy, r1, dx, dy, rc) {
    const d = Math.hypot(dx, dy), a = (r1 * r1 - rc * rc + d * d) / (2 * d), h = Math.sqrt(r1 * r1 - a * a);
    const ux = dx / d, uy = dy / d, px = cx + a * ux, py = cy + a * uy;
    const i1 = [px + h * uy, py - h * ux], i2 = [px - h * uy, py + h * ux];
    return `<path d="M ${r2(i1[0])} ${r2(i1[1])} A ${r1} ${r1} 0 1 0 ${r2(i2[0])} ${r2(i2[1])} A ${rc} ${rc} 0 0 1 ${r2(i1[0])} ${r2(i1[1])} Z"/>`;
  }
  function scallopEdge(x0, x1, y, n, depth) { // bumps going from x1 back to x0 (for closing shapes)
    const w = (x1 - x0) / n;
    let d = '';
    for (let i = 0; i < n; i++) {
      const xa = x1 - i * w, xb = xa - w;
      d += `Q ${r2((xa + xb) / 2)} ${r2(y + depth)} ${r2(xb)} ${y} `;
    }
    return d;
  }

  /* ---------- characters ---------- */
  // head centre at (0,0); feet at y = 144
  function critter(kind, x, y, s, o = {}) {
    const t = thin(s);
    const eyes = o.eyes || 'open';
    const arms = o.arms || 'down';
    let b = '';
    if (o.body !== false) {
      if (kind === 'cat' && o.tail !== false) b += tube('M 38 116 C 92 124 108 90 90 62', 15, s);
      if (kind === 'bunny' && o.tail !== false) b += `<path d="${scallopPath(56, 112, 13, 7, 0.18)}"/>`;
      b += `<path d="M -44 30 C -68 70 -68 130 -34 134 L 34 134 C 68 130 68 70 44 30 Z"/>`;
      b += `<ellipse cx="0" cy="94" rx="27" ry="29" ${t}/>`;
      if (o.feet !== false) b += `<ellipse cx="-27" cy="134" rx="20" ry="10.5"/><ellipse cx="27" cy="134" rx="20" ry="10.5"/>`;
      if (arms === 'down' || arms === 'up') b += `<ellipse cx="-41" cy="80" rx="12" ry="21" transform="rotate(-16 -41 80)"/>`;
      if (arms === 'down') b += `<ellipse cx="41" cy="80" rx="12" ry="21" transform="rotate(16 41 80)"/>`;
      if (arms === 'hold') {
        b += `<ellipse cx="-33" cy="62" rx="11" ry="20" transform="rotate(-48 -33 62)"/><ellipse cx="33" cy="62" rx="11" ry="20" transform="rotate(48 33 62)"/>`;
        b += o.held || '';
        b += `<ellipse cx="${-(o.pawX || 19)}" cy="${o.pawY || 78}" rx="11" ry="10"/><ellipse cx="${o.pawX || 19}" cy="${o.pawY || 78}" rx="11" ry="10"/>`;
      }
    }
    if (o.ears !== false) {
      if (kind === 'cat') {
        const ear = `<path d="M -60 -12 C -66 -50 -60 -80 -48 -86 C -40 -88 -24 -66 -12 -50 Z"/>` +
          `<path d="M -49 -38 C -52 -56 -49 -69 -45 -71 C -41 -71 -34 -62 -29 -54 Z" ${t}/>`;
        b += ear + mir(ear);
      } else if (kind === 'bunny') {
        const ear = `<ellipse cx="-24" cy="-80" rx="16" ry="44" transform="rotate(-9 -24 -80)"/>` +
          `<ellipse cx="-24" cy="-82" rx="7.5" ry="30" transform="rotate(-9 -24 -82)" ${t}/>`;
        b += ear + mir(ear);
      }
    }
    if (kind === 'frog') {
      b += `<ellipse cx="0" cy="0" rx="66" ry="46"/>`;
      b += `<circle cx="-30" cy="-36" r="20"/><circle cx="30" cy="-36" r="20"/>`;
      if (eyes === 'closed') b += `<path d="M -38 -35 Q -30 -28 -22 -35 M 22 -35 Q 30 -28 38 -35" fill="none" ${t}/>`;
      else if (eyes === 'happy') b += `<path d="M -38 -31 Q -30 -42 -22 -31 M 22 -31 Q 30 -42 38 -31" fill="none" ${t}/>`;
      else if (eyes !== 'none') b += dot(-30, -36, 6, 7.5) + dot(30, -36, 6, 7.5);
      b += dot(-6, -6, 1.8) + dot(6, -6, 1.8);
      b += `<path d="M -24 6 Q 0 26 24 6" fill="none" ${t}/>`;
      b += `<ellipse cx="-45" cy="6" rx="9" ry="5.5" ${t}/><ellipse cx="45" cy="6" rx="9" ry="5.5" ${t}/>`;
    } else {
      b += kind === 'cat' ? `<ellipse cx="0" cy="0" rx="63" ry="52"/>` : `<ellipse cx="0" cy="0" rx="57" ry="50"/>`;
      if (kind === 'cat' && o.stripes !== false && o.ears !== false) b += `<path d="M -9 -51 L -7 -41 M 0 -52 L 0 -42 M 9 -51 L 7 -41" fill="none" ${t}/>`;
      const ey = 6;
      if (eyes === 'open') b += dot(-24, ey, 5.5, 7) + dot(24, ey, 5.5, 7);
      else if (eyes === 'closed') b += `<path d="M -31 ${ey} Q -24 ${ey + 7} -17 ${ey} M 17 ${ey} Q 24 ${ey + 7} 31 ${ey}" fill="none" ${t}/>`;
      else if (eyes === 'happy') b += `<path d="M -31 ${ey + 4} Q -24 ${ey - 5} -17 ${ey + 4} M 17 ${ey + 4} Q 24 ${ey - 5} 31 ${ey + 4}" fill="none" ${t}/>`;
      if (kind === 'cat') b += `<path d="M -5.5 16 Q 0 13 5.5 16 Q 3 21 0 21 Q -3 21 -5.5 16 Z" fill="${INK}" stroke="none"/>`;
      else b += dot(0, 16, 4.5, 3.4);
      if (o.mouth === 'open') b += `<path d="M -8 23 Q 0 36 8 23 Z" ${t}/>`;
      else b += `<path d="M -9 24 Q -4.5 30 0 24 Q 4.5 30 9 24" fill="none" ${t}/>`;
      b += `<ellipse cx="-42" cy="20" rx="9" ry="5.5" ${t}/><ellipse cx="42" cy="20" rx="9" ry="5.5" ${t}/>`;
    }
    if (o.body !== false && arms === 'up') b += `<ellipse cx="68" cy="26" rx="12" ry="22" transform="rotate(32 68 26)"/>`;
    b += o.after || '';
    return G(x, y, s, b, o.rot || 0, o.flip);
  }

  /* ---------- pages ---------- */
  function pCover() {
    let b = '';
    for (const [x, y, r] of [[70, 80, 12], [530, 90, 14], [90, 300, 9], [515, 290, 10], [300, 300, 8]]) b += sparkle(x, y, r);
    b += star(150, 70, 14, -10) + star(450, 66, 12, 12);
    b += heart(60, 210, 1, -15) + heart(545, 205, 1.1, 15);
    b += txt(300, 175, 76, 'DIAS', 4.2) + txt(300, 262, 76, 'FOFOS', 4.2);
    // ground
    b += `<path d="M 10 640 C 160 610 440 610 590 640 L 590 810 L 10 810 Z"/>`;
    b += critter('bunny', 150, 520, 0.9, { arms: 'down', eyes: 'happy' });
    b += critter('frog', 450, 535, 0.86, { arms: 'up' });
    b += critter('cat', 300, 500, 1.04, {
      arms: 'hold', held: G(0, 74, 1, `<path d="${HEART}" transform="scale(1.5)"/>`), pawY: 72, pawX: 22
    });
    b += stemFlower(60, 720, 50, 13) + stemFlower(545, 730, 46, 12, 6) + tulip(95, 750, 40) + tulip(505, 760, 38);
    b += tuft(200, 700) + tuft(380, 690) + tuft(300, 745) + tuft(450, 760, 0.9) + tuft(150, 765, 0.9);
    b += txt(300, 360, 20, 'LIVRO DE COLORIR', 2);
    return b;
  }

  function pBreakfast() {
    let b = '';
    let st = '';
    for (let x = 50; x <= 550; x += 50) st += `M ${x} 20 L ${x} 520 `;
    b += tline(st);
    // picture + clock
    b += `<rect x="36" y="118" width="72" height="88" rx="8"/><rect x="46" y="128" width="52" height="68" rx="4" ${thin()}/>` + heart(72, 163, 1.05);
    let ticks = '';
    for (let i = 0; i < 12; i++) { const a = i * Math.PI / 6; ticks += `M ${r2(Math.cos(a) * 21)} ${r2(Math.sin(a) * 21)} L ${r2(Math.cos(a) * 25)} ${r2(Math.sin(a) * 25)} `; }
    b += tline('M 528 116 L 528 136') + dot(528, 114, 3.5) +
      G(528, 172, 1, `<circle r="36"/><circle r="29" ${thin()}/>` + tline(ticks) + line('M 0 0 L 0 -17 M 0 0 L 12 6') + dot(0, 0, 3.6));
    // window
    const win = 'M 176 84 H 424 Q 440 84 440 100 V 292 Q 440 308 424 308 H 176 Q 160 308 160 292 V 100 Q 160 84 176 84 Z';
    const glass = 'M 180 96 H 420 Q 428 96 428 104 V 288 Q 428 296 420 296 H 180 Q 172 296 172 288 V 104 Q 172 96 180 96 Z';
    b += `<path d="${win}"/>`;
    b += clipped(glass,
      sun(388, 140, 22) + cloud(240, 140, 0.72) +
      `<path d="M 160 262 C 220 228 262 236 300 252 C 342 230 392 226 440 250 L 440 310 L 160 310 Z"/>` +
      tube('M 300 90 L 300 300', 7) + tube('M 166 196 L 434 196', 7));
    b += `<rect x="146" y="300" width="308" height="18" rx="8"/>`;
    // cactus on the sill
    b += `<rect x="391" y="226" width="20" height="50" rx="10"/><path d="M 391 254 Q 378 254 378 244 L 378 238" fill="none"/>` +
      tube('M 410 250 Q 422 250 422 238', 8) + `<rect x="391" y="226" width="20" height="50" rx="10" fill="none"/>` +
      `<path d="M 384 272 L 418 272 L 414 300 L 388 300 Z"/><rect x="380" y="266" width="42" height="11" rx="4"/>`;
    // curtains + rod
    const curtain = `<path d="M 122 70 L 206 70 C 200 140 176 196 178 250 C 180 300 200 334 196 356 L 122 356 Z"/>` +
      tline('M 146 76 C 146 150 140 200 146 262 M 172 76 C 170 130 158 180 160 238') +
      `<rect x="118" y="238" width="68" height="18" rx="9" transform="rotate(-8 152 247)"/>`;
    b += curtain + `<g transform="translate(600 0) scale(-1 1)">${curtain}</g>`;
    b += tube('M 112 66 L 488 66', 6) + `<circle cx="106" cy="66" r="9"/><circle cx="494" cy="66" r="9"/>`;
    b += sparkle(76, 262, 12) + sparkle(540, 250, 10) + sparkle(300, 42, 9);
    // cat behind the table
    b += critter('cat', 300, 428, 1.12, { arms: 'none', tail: false });
    // table top and tablecloth
    b += `<rect x="6" y="520" width="588" height="134"/>`;
    let cl = 'M 6 652 L 594 652 L 594 736 L 580 736 ' + scallopEdge(20, 580, 736, 14, 30) + 'L 6 736 Z';
    let checks = '';
    for (let x = 60; x <= 540; x += 40) checks += `M ${x} 652 L ${x} 736 `;
    checks += 'M 0 694 L 600 694';
    b += clipped(cl, tline(checks));
    b += tline('M 6 768 L 594 768 M 120 736 L 120 768 M 300 750 L 300 768 M 470 740 L 470 768 M 210 768 L 210 790 M 390 768 L 390 790');
    // paws on the table
    b += `<ellipse cx="208" cy="550" rx="18" ry="12"/><ellipse cx="392" cy="550" rx="18" ry="12"/>`;
    // pancakes
    b += `<ellipse cx="300" cy="614" rx="106" ry="26"/><ellipse cx="300" cy="610" rx="80" ry="15" ${thin()}/>`;
    for (const yy of [586, 566, 546, 526]) b += `<rect x="234" y="${yy}" width="132" height="24" rx="12"/>`;
    b += `<path d="M 246 532 C 270 518 330 518 354 532 C 356 546 348 552 344 544 C 342 558 330 560 329 546 C 312 551 292 549 278 545 C 276 559 262 561 263 547 C 254 549 244 543 246 532 Z" ${thin()}/>`;
    b += `<rect x="283" y="511" width="34" height="19" rx="5"/>`;
    b += mug(116, 640, 1, 'heart');
    // strawberries bowl
    b += strawberry(462, 576, 1.1, -14) + strawberry(492, 568, 1.15, 6) + strawberry(516, 582, 1.05, 22);
    b += clipped('M 424 590 Q 426 642 482 644 Q 538 642 540 590 Z', tline('M 420 612 Q 482 626 544 612'));
    return b;
  }

  function pPicnic() {
    let b = '';
    b += sun(104, 112, 40) + cloud(330, 100, 1.1) + cloud(250, 205, 0.6);
    b += `<path d="M 6 395 C 120 320 240 340 330 385 C 420 335 520 325 594 360 L 594 810 L 6 810 Z"/>`;
    // tree
    b += `<path d="M 474 486 C 484 460 486 420 486 370 L 506 370 C 506 420 508 460 520 486 Z"/>`;
    b += `<path d="${scallopPath(498, 310, 62, 9, 0.17, 0.2)}"/>`;
    for (const [x, y] of [[470, 290], [520, 300], [495, 335], [535, 335], [462, 330], [505, 268]]) b += `<circle cx="${x}" cy="${y}" r="7.5" ${thin()}/>`;
    b += `<path d="M 6 470 C 160 440 400 445 594 468 L 594 810 L 6 810 Z"/>`;
    b += stemFlower(56, 540, 40, 11) + stemFlower(560, 540, 36, 10, 6) + tuft(150, 500) + tuft(260, 480) + tuft(560, 600) + tuft(30, 610);
    // blanket
    const blank = 'M 92 545 L 508 545 L 566 742 L 34 742 Z';
    let g = '';
    for (let i = 1; i < 6; i++) g += `M ${r2(92 + i * 416 / 6)} 545 L ${r2(34 + i * 532 / 6)} 742 `;
    g += 'M 0 592 L 600 592 M 0 642 L 600 642 M 0 694 L 600 694';
    b += clipped(blank, tline(g));
    // friends
    const melon = `<path d="M -30 58 Q 0 106 30 58 Z"/>` + tline('M -23 64 Q 0 96 23 64') +
      dot(-10, 70, 2, 3) + dot(0, 76, 2, 3) + dot(10, 70, 2, 3) + dot(-4, 64, 2, 3) + dot(6, 63, 2, 3);
    b += critter('cat', 196, 490, 0.95, { arms: 'hold', held: melon, pawY: 66, pawX: 26 });
    b += critter('frog', 406, 506, 0.9, { arms: 'up' });
    // basket
    b += tube('M 428 664 C 430 610 524 610 526 664', 8);
    b += `<path d="M 422 662 Q 440 638 460 656 Q 476 636 494 656 Q 512 640 530 662 Z"/>`;
    b += clipped('M 414 662 L 540 662 L 530 732 Q 528 742 516 742 L 438 742 Q 426 742 424 732 Z', tline('M 400 686 L 560 686 M 400 710 L 560 710 M 446 650 L 446 750 M 477 650 L 477 750 M 508 650 L 508 750'));
    b += `<rect x="408" y="656" width="138" height="14" rx="7"/>`;
    // food
    b += `<ellipse cx="150" cy="712" rx="62" ry="15"/>`;
    const sand = (x, y, rot) => G(x, y, 1, `<path d="M -24 18 L 0 -22 L 24 18 Z"/><path d="M -15 13 L 0 -12 L 15 13 Z" ${thin()}/>` + tline('M -15 13 Q -8 8 -2 13 Q 5 8 15 13'), rot);
    b += sand(128, 692, -6) + sand(170, 694, 8);
    b += `<rect x="258" y="664" width="34" height="54" rx="10"/><rect x="266" y="646" width="18" height="20" rx="4"/><rect x="263" y="636" width="24" height="11" rx="4"/>` +
      `<rect x="258" y="680" width="34" height="22" ${thin()}/>` + heart(275, 691, 0.42);
    b += cookie(334, 716, 0.62) + cookie(360, 700, 0.55, 30);
    b += butterfly(250, 300, 0.9, -15) + butterfly(140, 250, 0.7, 12);
    return b;
  }

  function pBedtime() {
    let b = '';
    // framed picture
    b += `<rect x="178" y="188" width="104" height="86" rx="8"/><rect x="189" y="199" width="82" height="64" rx="4" ${thin()}/>` +
      cloud(230, 236, 0.5) + star(252, 214, 7);
    // window
    b += `<path d="M 372 326 L 372 230 A 88 88 0 0 1 548 230 L 548 326 Z"/>`;
    const gl = 'M 384 318 L 384 230 A 76 76 0 0 1 536 230 L 536 318 Z';
    b += clipped(gl, crescent(480, 222, 30, 16, -10, 27) + star(418, 214, 9, 10) + star(450, 284, 7) + star(512, 290, 8, -12) + sparkle(420, 270, 7) + sparkle(470, 170, 6));
    b += `<rect x="362" y="318" width="196" height="16" rx="7"/>`;
    // garland
    const P = t => [Math.pow(1 - t, 2) * 30 + 2 * (1 - t) * t * 300 + t * t * 570, 70 + 160 * t * (1 - t)];
    b += line('M 30 70 Q 300 150 570 70', 1, TW);
    [0.1, 0.24, 0.38, 0.52, 0.66, 0.8, 0.93].forEach((t, i) => {
      const [x, y] = P(t);
      b += tline(`M ${r2(x)} ${r2(y)} L ${r2(x)} ${r2(y + 12)}`);
      b += i % 2 ? heart(x, y + 24, 0.62) : star(x, y + 25, 13);
    });
    // floor + rug
    b += tline('M 6 600 L 594 600');
    b += `<ellipse cx="300" cy="712" rx="222" ry="52"/><ellipse cx="300" cy="712" rx="186" ry="40" ${thin()}/><ellipse cx="300" cy="712" rx="148" ry="28" ${thin()}/>`;
    // nightstand + lamp + books
    b += `<rect x="418" y="586" width="14" height="26" rx="4"/><rect x="508" y="586" width="14" height="26" rx="4"/>`;
    b += `<rect x="412" y="488" width="116" height="100" rx="6"/><rect x="402" y="476" width="136" height="16" rx="6"/>` +
      `<rect x="428" y="508" width="84" height="32" rx="5" ${thin()}/><rect x="428" y="548" width="84" height="30" rx="5" ${thin()}/>` + dot(470, 524, 4) + dot(470, 563, 4);
    b += tube('M 452 472 L 452 428', 6) + `<ellipse cx="452" cy="472" rx="22" ry="7"/>` +
      `<path d="M 418 432 L 486 432 L 472 380 L 432 380 Z"/>` + tline('M 444 388 L 440 424 M 460 388 L 464 424');
    b += `<rect x="492" y="460" width="36" height="16" rx="3"/><rect x="496" y="444" width="30" height="16" rx="3"/>`;
    // bed
    b += `<rect x="86" y="520" width="262" height="54" rx="12"/>`;
    b += `<rect x="86" y="568" width="262" height="30" rx="6"/>`;
    b += `<path d="M 30 652 L 30 396 Q 30 350 62 350 Q 94 350 94 396 L 94 652 Z"/>` + heart(62, 420, 0.8);
    b += `<rect x="96" y="466" width="112" height="58" rx="27"/>` + tline('M 112 478 Q 108 494 112 510 M 194 478 Q 198 494 194 510');
    b += critter('cat', 160, 470, 0.72, { body: false, eyes: 'closed' });
    const blanket = 'M 182 524 C 190 492 232 476 268 484 C 300 490 334 500 350 516 L 350 606 ' + scallopEdge(182, 350, 606, 6, 14) + 'Z';
    b += `<path d="${blanket}"/>`;
    b += heart(232, 548, 0.55) + heart(296, 532, 0.5, 10) + heart(266, 580, 0.55, -8) + heart(326, 572, 0.5) + star(212, 586, 8) + star(310, 600, 0, 0);
    b += tline('M 196 528 C 214 512 248 502 274 506');
    b += `<ellipse cx="208" cy="518" rx="15" ry="10"/>`;
    b += `<path d="M 336 652 L 336 474 Q 336 448 360 448 Q 384 448 384 474 L 384 652 Z"/>`;
    // slippers
    const slip = (x, y, rot) => G(x, y, 1, `<ellipse rx="26" ry="12"/><ellipse cx="6" cy="-2" rx="12" ry="6" ${thin()}/><circle cx="-15" cy="-7" r="7"/>`, rot);
    b += slip(220, 700, -6) + slip(268, 714, 4);
    // zzz
    b += line('M 214 404 H 228 L 214 418 H 228 M 240 368 H 258 L 240 386 H 258 M 268 324 H 290 L 268 346 H 290');
    return b;
  }

  function pCafeShop() {
    let b = '';
    b += cloud(110, 78, 0.8) + cloud(486, 72, 0.9) + sparkle(300, 60, 10) + sparkle(220, 46, 7) + sparkle(380, 48, 7);
    b += `<rect x="56" y="140" width="488" height="536"/>`;
    b += `<rect x="44" y="126" width="512" height="26" rx="8"/>`;
    b += `<rect x="176" y="164" width="248" height="66" rx="16"/>` + txt(300, 213, 44, 'CAFÉ');
    b += heart(144, 197, 0.9, -10) + heart(456, 197, 0.9, 10);
    // bricks
    b += `<rect x="70" y="236" width="36" height="14" rx="3" ${thin()}/><rect x="494" y="236" width="36" height="14" rx="3" ${thin()}/>` +
      `<rect x="70" y="600" width="40" height="15" rx="3" ${thin()}/><rect x="96" y="618" width="40" height="15" rx="3" ${thin()}/><rect x="500" y="546" width="38" height="15" rx="3" ${thin()}/>`;
    // awning
    const aw = 'M 68 250 L 532 250 L 548 296 ' + scallopEdge(52, 548, 296, 8, 28) + 'L 52 296 Z';
    let sl = '';
    for (let i = 1; i < 8; i++) sl += `M ${r2(68 + i * 58)} 250 L ${r2(52 + i * 62)} 296 `;
    b += clipped(aw, tline(sl));
    // windows
    const shop = (x0, inner) => `<rect x="${x0}" y="336" width="152" height="152" rx="12"/>` +
      clipped(`M ${x0 + 12} 346 H ${x0 + 140} Q ${x0 + 142} 346 ${x0 + 142} 348 V 476 Q ${x0 + 142} 478 ${x0 + 140} 478 H ${x0 + 12} Q ${x0 + 10} 478 ${x0 + 10} 476 V 348 Q ${x0 + 10} 346 ${x0 + 12} 346 Z`, inner);
    let cake = tube('M 162 460 L 162 478', 8) + `<ellipse cx="162" cy="478" rx="22" ry="6"/><ellipse cx="162" cy="456" rx="48" ry="8"/>`;
    cake += `<rect x="126" y="414" width="72" height="40" rx="6"/><path d="M 126 424 Q 126 414 136 414 L 188 414 Q 198 414 198 424 Q 190 432 184 424 Q 176 436 168 424 Q 158 434 150 424 Q 142 434 134 424 Q 130 430 126 424 Z" ${thin()}/>`;
    cake += `<rect x="138" y="380" width="48" height="36" rx="6"/><path d="M 138 390 Q 138 380 148 380 L 176 380 Q 186 380 186 390 Q 180 398 174 390 Q 166 400 160 390 Q 152 398 146 390 Q 142 396 138 390 Z" ${thin()}/>`;
    cake += tline('M 162 372 Q 164 362 172 360') + `<circle cx="162" cy="373" r="8"/>`;
    b += shop(86, cake);
    let cup = '';
    const bP = t => [376 + 128 * t, 362 + 18 * Math.sin(Math.PI * t)];
    cup += line('M 376 362 Q 440 398 504 362', 1, TW);
    for (const t of [0.12, 0.32, 0.52, 0.72, 0.9]) { const [x, y] = bP(t); cup += `<path d="M ${r2(x - 8)} ${r2(y - 1)} L ${r2(x + 8)} ${r2(y - 1)} L ${r2(x)} ${r2(y + 14)} Z" ${thin()}/>`; }
    cup += cupcake(402, 478, 0.78) + cupcake(462, 478, 0.78);
    b += shop(362, cup);
    // flower boxes
    const box = (x0) => leaf(x0 + 30, 510, 22, -140) + leaf(x0 + 130, 510, 22, -40) + flower(x0 + 24, 506, 10) + flower(x0 + 56, 500, 11, 6) + flower(x0 + 88, 504, 10) + flower(x0 + 118, 499, 11) + flower(x0 + 144, 506, 9, 6) +
      `<rect x="${x0}" y="510" width="160" height="34" rx="8"/>`;
    b += box(82) + box(358);
    // door
    b += `<path d="M 254 674 L 254 372 A 46 46 0 0 1 346 372 L 346 674 Z"/>`;
    b += `<path d="M 270 470 L 270 378 A 30 30 0 0 1 330 378 L 330 470 Z"/>` + heart(300, 420, 0.9);
    b += `<rect x="268" y="540" width="64" height="112" rx="6" ${thin()}/>` + dot(334, 512, 5);
    b += tline('M 300 476 L 278 498 M 300 476 L 322 498') + dot(300, 476, 3);
    b += `<rect x="262" y="496" width="76" height="26" rx="6"/>` + txt(300, 515, 13, 'ABERTO', 1.6);
    b += `<rect x="238" y="668" width="124" height="14" rx="5"/>`;
    // sidewalk
    b += tline('M 6 724 L 594 724 M 60 676 L 60 724 M 170 682 L 170 724 M 430 682 L 430 724 M 540 676 L 540 724 M 110 724 L 110 790 M 230 724 L 230 790 M 370 724 L 370 790 M 490 724 L 490 790');
    // friends
    const coffee = tube('M 16 60 C 30 60 30 78 15 78', 5) + `<path d="M -18 52 L 18 52 L 15 86 Q 14 92 8 92 L -8 92 Q -14 92 -15 86 Z"/>` +
      `<rect x="-22" y="44" width="44" height="10" rx="4"/>` + tline('M -8 36 C -14 28 -4 22 -8 14 M 6 36 C 0 28 10 22 6 14');
    b += critter('cat', 456, 628, 0.72, { arms: 'hold', held: coffee, pawY: 74, pawX: 21 });
    b += critter('frog', 150, 646, 0.6, { arms: 'up' });
    return b;
  }

  function pGarden() {
    let b = '';
    b += sun(486, 110, 42) + cloud(124, 96, 0.9) + cloud(292, 66, 0.6);
    b += `<rect x="6" y="372" width="588" height="14" rx="4"/><rect x="6" y="418" width="588" height="14" rx="4"/>`;
    for (let x = 16; x < 590; x += 44) b += `<path d="M ${x} 462 L ${x} 352 Q ${x + 15} 328 ${x + 30} 352 L ${x + 30} 462 Z"/>`;
    b += `<path d="M 6 452 C 200 432 400 440 594 456 L 594 810 L 6 810 Z"/>`;
    b += butterfly(196, 290, 0.95, -12) + butterfly(388, 236, 0.75, 14);
    // stones
    b += `<ellipse cx="300" cy="712" rx="40" ry="13"/><ellipse cx="262" cy="752" rx="34" ry="11"/><ellipse cx="318" cy="782" rx="36" ry="11"/>`;
    // bunny with bouquet
    const bouquet = tube('M -10 86 L -14 52', 4) + tube('M 0 86 L 0 44', 4) + tube('M 10 86 L 14 52', 4) +
      flower(-15, 50, 10) + flower(15, 50, 10, 6) + flower(0, 40, 11) +
      `<path d="M -22 66 L 22 66 L 6 104 L -6 104 Z"/>` + tline('M -10 66 L -2 104 M 10 66 L 2 104');
    b += critter('bunny', 300, 524, 1.0, { arms: 'hold', held: bouquet, pawY: 74, pawX: 20 });
    // watering can
    const can = tube('M 26 -16 L 60 -52', 7) + G(64, -56, 1, `<ellipse rx="7" ry="11"/>`, 40) +
      tube('M -22 -50 C -22 -80 22 -80 22 -50', 7) +
      `<path d="M -32 0 L 32 0 L 28 -50 L -28 -50 Z"/><rect x="-32" y="-56" width="64" height="10" rx="4"/>` + heart(0, -24, 0.65);
    b += G(104, 652, 1, can) + drop(184, 614, 0.5) + drop(196, 632, 0.45) + drop(178, 640, 0.42);
    // flowers
    b += stemFlower(460, 720, 120, 16, 5, 2) + stemFlower(520, 740, 90, 14, 6, 1) + stemFlower(560, 700, 140, 12, 5, 2);
    b += tulip(52, 740, 56) + tulip(90, 764, 44) + tulip(140, 780, 36);
    b += mushroom(196, 770, 0.8) + mushroom(226, 782, 0.55);
    // snail
    let sp = 'M 0 0';
    for (let i = 1; i <= 30; i++) { const a = i * 0.45, r = i * 0.62; sp += ` L ${r2(Math.cos(a) * r)} ${r2(Math.sin(a) * r)}`; }
    b += G(392, 760, 1, `<path d="M -28 18 L 30 18 Q 42 18 42 6 L 42 -10 Q 42 -20 34 -20 Q 26 -20 26 -10 L 26 4 Z"/>` +
      tline('M 31 -18 L 26 -32 M 38 -18 L 42 -32') + dot(26, -32, 2.5) + dot(42, -32, 2.5) + dot(36, -10, 2, 2.6) +
      `<circle cx="0" cy="-4" r="22"/>` + tline(sp));
    b += tuft(30, 520) + tuft(130, 480) + tuft(420, 500) + tuft(570, 520) + tuft(350, 600) + tuft(220, 590) + tuft(560, 780, 0.9);
    return b;
  }

  function pRain() {
    let b = '';
    b += cloud(150, 92, 1.6) + cloud(430, 82, 1.8) + cloud(298, 132, 1.25, true);
    for (const [x, y, s] of [[56, 236, 0.9], [112, 298, 0.8], [70, 368, 0.9], [176, 228, 0.7], [500, 228, 0.8], [548, 300, 0.9], [520, 380, 0.7], [470, 400, 0.6], [150, 372, 0.6], [32, 300, 0.6]]) b += drop(x, y, s);
    // houses
    b += `<rect x="34" y="404" width="92" height="74"/><path d="M 24 408 L 80 356 L 136 408 Z"/>` +
      `<rect x="48" y="420" width="26" height="24" rx="3"/>` + tline('M 61 420 L 61 444 M 48 432 L 74 432') + `<rect x="88" y="430" width="24" height="48" rx="4"/>`;
    b += `<rect x="530" y="340" width="20" height="40" rx="2"/>`;
    b += `<rect x="472" y="394" width="96" height="84"/><path d="M 460 398 L 520 344 L 580 398 Z"/>` +
      `<rect x="486" y="414" width="30" height="26" rx="3"/>` + tline('M 501 414 L 501 440 M 486 427 L 516 427') + `<rect x="528" y="426" width="26" height="52" rx="4"/>`;
    b += `<path d="M 6 470 C 200 456 400 456 594 470 L 594 810 L 6 810 Z"/>`;
    // puddles
    b += `<ellipse cx="300" cy="640" rx="122" ry="24"/><ellipse cx="300" cy="642" rx="80" ry="12" ${thin()}/>`;
    b += `<ellipse cx="110" cy="680" rx="62" ry="14"/><ellipse cx="500" cy="560" rx="50" ry="11"/>`;
    // umbrella (behind the frog)
    let canopy = 'M -130 -150 Q -128 -270 0 -278 Q 128 -270 130 -150 ';
    for (let i = 0; i < 5; i++) { const xa = 130 - i * 52, xb = xa - 52; canopy += `Q ${xa - 26} -170 ${xb} -150 `; }
    canopy += 'Z';
    const ribs = tline('M 0 -278 Q -46 -230 -78 -150 M 0 -278 Q -14 -220 -26 -150 M 0 -278 Q 14 -220 26 -150 M 0 -278 Q 46 -230 78 -150');
    b += G(366, 492, 1, tube('M 0 -150 L 0 6', 7) + tube('M 0 4 L 0 26 Q 0 38 12 38 Q 22 38 22 28', 9) + `<path d="${canopy}"/>` + ribs +
      tube('M 0 -278 L 0 -292', 5) + `<circle cx="0" cy="-296" r="6"/>`, -14);
    const boot = `<path d="M -42 104 L -14 104 L -13 136 Q -13 145 -22 145 L -50 145 Q -59 145 -57 136 Q -55 128 -42 126 Z"/><rect x="-45" y="100" width="34" height="11" rx="5"/>`;
    b += critter('frog', 290, 486, 1.0, { arms: 'up', feet: false, after: boot + mir(boot) });
    b += duck(110, 664, 1.15);
    b += tulip(470, 740, 60) + tulip(512, 760, 46) + tulip(548, 742, 54) + mushroom(210, 760, 0.75);
    b += tuft(40, 560) + tuft(200, 520) + tuft(420, 520) + tuft(570, 640) + tuft(380, 730) + tuft(60, 760);
    b += drop(430, 680, 0.5) + drop(560, 530, 0.5) + drop(40, 470, 0.5);
    return b;
  }

  function pBeach() {
    let b = '';
    b += sun(98, 100, 40) + cloud(392, 112, 0.9);
    b += line('M 236 90 Q 244 80 252 90 Q 260 80 268 90 M 290 120 Q 297 112 304 120 Q 311 112 318 120 M 470 64 Q 477 56 484 64 Q 491 56 498 64', 1, TW);
    // sea
    b += `<rect x="6" y="280" width="588" height="200"/>`;
    let wv = '';
    for (const [y, off] of [[322, 0], [362, 20], [404, 8]]) {
      wv += `M ${6 - off} ${y} `;
      for (let x = 6 - off; x < 600; x += 40) wv += `Q ${x + 10} ${y - 10} ${x + 20} ${y} Q ${x + 30} ${y + 10} ${x + 40} ${y} `;
    }
    b += tline(wv);
    b += G(214, 266, 1, `<path d="M 2 0 L 2 -62 L 36 0 Z"/><path d="M -3 0 L -3 -48 L -30 0 Z"/><path d="M -38 4 L 38 4 L 26 22 L -26 22 Z"/>`);
    b += `<path d="M 6 446 C 120 424 220 466 320 444 C 420 422 500 458 594 440 L 594 810 L 6 810 Z"/>`;
    b += tline('M 40 470 Q 60 466 80 470 M 520 476 Q 540 472 560 476 M 300 480 Q 320 476 340 480');
    // umbrella
    b += tube('M 470 334 L 470 690', 7);
    let can = 'M 360 380 Q 362 270 470 262 Q 578 270 580 380 ';
    for (let i = 0; i < 5; i++) { const xa = 580 - i * 44, xb = xa - 44; can += `Q ${xa - 22} 362 ${xb} 380 `; }
    b += `<path d="${can}Z"/>` + tline('M 470 262 Q 420 300 404 380 M 470 262 Q 452 310 448 380 M 470 262 Q 488 310 492 380 M 470 262 Q 520 300 536 380');
    b += tube('M 470 262 L 470 248', 5) + `<circle cx="470" cy="244" r="6"/>`;
    // towel
    b += clipped('M 180 640 L 420 640 L 440 716 L 160 716 Z', tline('M 220 630 L 210 720 M 260 630 L 256 720 M 340 630 L 344 720 M 380 630 L 390 720'));
    // cat with ice cream + sunglasses
    const shades = `<rect x="-42" y="-5" width="32" height="22" rx="10"/><rect x="10" y="-5" width="32" height="22" rx="10"/>` +
      line('M -10 2 Q 0 -4 10 2 M -42 2 L -58 -4 M 42 2 L 58 -4') + tline('M -32 0 L -24 0 M 20 0 L 28 0');
    b += critter('cat', 296, 520, 1.0, { arms: 'hold', held: iceCream(0, 76, 0.95, 2), pawY: 86, pawX: 19, after: shades });
    // sandcastle
    const tw = (x, y, w, h) => `<path d="M ${x} ${y + h} L ${x} ${y} L ${x + w * 0.25} ${y} L ${x + w * 0.25} ${y + 8} L ${x + w * 0.5 - 4} ${y + 8} L ${x + w * 0.5 - 4} ${y} L ${x + w * 0.5 + 4} ${y} L ${x + w * 0.5 + 4} ${y + 8} L ${x + w * 0.75} ${y + 8} L ${x + w * 0.75} ${y} L ${x + w} ${y} L ${x + w} ${y + h} Z"/>`;
    b += tline('M 92 594 L 92 566') + `<path d="M 92 566 L 112 572 L 92 580 Z" ${thin()}/>`;
    b += tw(70, 594, 44, 50) + tw(36, 630, 112, 60) + `<path d="M 82 690 L 82 666 Q 92 654 102 666 L 102 690 Z"/>`;
    b += tw(30, 660, 30, 32) + tw(124, 662, 30, 30);
    // bucket & spade
    b += tube('M 196 712 L 226 660', 5) + `<path d="M 222 656 L 238 646 Q 244 652 236 664 L 226 668 Z"/>`;
    b += tube('M 168 722 C 168 690 214 690 214 722', 4) + `<path d="M 164 718 L 218 718 L 210 770 L 172 770 Z"/>` + star(191, 744, 9);
    // starfish, shells, crab
    b += G(536, 740, 1, `<path d="${starPath(24, 11)}"/>` + dot(-6, -4, 1.8) + dot(6, -4, 1.8) + tline('M -4 4 Q 0 7 4 4'), 12);
    const shell = (x, y, rot) => G(x, y, 1, `<path d="M -16 6 Q -18 -16 0 -18 Q 18 -16 16 6 Q 0 12 -16 6 Z"/>` + tline('M 0 9 L 0 -16 M -8 8 L -10 -12 M 8 8 L 10 -12') + `<rect x="-6" y="6" width="12" height="7" rx="3"/>`, rot);
    b += shell(420, 744, -10) + shell(466, 756, 14);
    b += G(330, 744, 1, `<circle cx="-30" cy="-12" r="9"/><circle cx="30" cy="-12" r="9"/>` + tline('M -24 -6 L -16 2 M 24 -6 L 16 2 M -14 6 L -26 14 M 14 6 L 26 14') +
      `<ellipse cx="0" cy="4" rx="22" ry="15"/>` + tline('M -6 -10 L -8 -22 M 6 -10 L 8 -22') + dot(-8, -24, 3) + dot(8, -24, 3) + tline('M -5 6 Q 0 10 5 6'));
    return b;
  }

  function pXmas() {
    let b = '';
    const Q = (t, a, c, e) => [Math.pow(1 - t, 2) * a[0] + 2 * (1 - t) * t * c[0] + t * t * e[0], Math.pow(1 - t, 2) * a[1] + 2 * (1 - t) * t * c[1] + t * t * e[1]];
    // window with snow
    b += `<rect x="48" y="126" width="184" height="214" rx="14"/>`;
    b += clipped('M 68 140 H 212 Q 220 140 220 148 V 320 Q 220 328 212 328 H 68 Q 60 328 60 320 V 148 Q 60 140 68 140 Z',
      `<path d="M 50 300 Q 140 262 230 296 L 230 340 L 50 340 Z"/>` +
      `<circle cx="168" cy="282" r="18"/><circle cx="168" cy="254" r="13"/>` + dot(164, 252, 1.8) + dot(172, 252, 1.8) +
      `<path d="M 168 257 L 182 260 L 168 261 Z" ${thin()}/>` + `<rect x="156" y="232" width="24" height="9" rx="2"/><rect x="160" y="218" width="16" height="16" rx="2"/>` +
      sparkle(90, 180, 8) + sparkle(130, 210, 6) + sparkle(196, 176, 7) + sparkle(100, 250, 6) + sparkle(205, 220, 5));
    b += `<rect x="38" y="334" width="204" height="16" rx="7"/>`;
    // garland
    b += tube('M 6 62 Q 150 118 300 62 Q 450 118 594 62', 12);
    for (const [t, half] of [[0.15, 0], [0.4, 0], [0.65, 0], [0.88, 0], [0.12, 1], [0.37, 1], [0.62, 1], [0.86, 1]]) {
      const [x, y] = half ? Q(t, [300, 62], [450, 118], [594, 62]) : Q(t, [6, 62], [150, 118], [300, 62]);
      b += G(x, y + 14, 1, `<rect x="-5" y="-6" width="10" height="7" rx="2"/><path d="M 0 0 C 9 6 9 18 0 24 C -9 18 -9 6 0 0 Z"/>`);
    }
    // wreath
    b += tube('M 290 196 A 34 34 0 1 1 289.9 196', 14) + dot(270, 220, 3.2) + dot(312, 214, 3.2) + dot(300, 254, 3.2) + dot(266, 248, 3.2);
    b += G(290, 262, 1, `<ellipse cx="-12" cy="0" rx="12" ry="8" transform="rotate(-20 -12 0)"/><ellipse cx="12" cy="0" rx="12" ry="8" transform="rotate(20 12 0)"/>` +
      `<path d="M -4 4 L -12 22 L -4 18 Z"/><path d="M 4 4 L 12 22 L 4 18 Z"/><circle r="5.5"/>`);
    b += tline('M 6 640 L 594 640 M 100 640 L 90 790 M 220 640 L 214 790 M 380 640 L 386 790 M 500 640 L 510 790');
    // tree
    const tier = (top, bot, hw, n) => `M 450 ${top} L ${450 - hw} ${bot} ` + (() => { let d = ''; const w = 2 * hw / n; for (let i = 0; i < n; i++) { const xa = 450 - hw + i * w; d += `Q ${r2(xa + w / 2)} ${bot + 16} ${r2(xa + w)} ${bot} `; } return d; })() + 'Z';
    b += `<path d="M 422 560 L 478 560 L 472 610 L 428 610 Z"/>`;
    const t3 = tier(380, 556, 116, 5), t2 = tier(290, 444, 92, 4), t1 = tier(196, 334, 66, 3);
    b += clipped(t3, line('M 320 490 Q 450 546 580 470', 1, TW)) + clipped(t2, line('M 340 380 Q 450 430 560 360', 1, TW)) + clipped(t1, line('M 370 290 Q 450 320 530 260', 1, TW));
    for (const [x, y] of [[436, 296], [468, 312], [404, 406], [462, 380], [500, 418], [390, 520], [440, 520], [496, 506], [530, 534], [356, 540]]) {
      b += `<rect x="${x - 4}" y="${y - 14}" width="8" height="6" rx="2"/><circle cx="${x}" cy="${y}" r="10"/>`;
    }
    b += star(450, 188, 28);
    // presents
    const gift = (x, y, w, h, bow) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="4"/><rect x="${x - 5}" y="${y - 12}" width="${w + 10}" height="16" rx="4"/>` +
      `<rect x="${x + w / 2 - 7}" y="${y - 12}" width="14" height="${h + 12}"/>` +
      (bow ? G(x + w / 2, y - 16, 1, `<ellipse cx="-12" cy="0" rx="12" ry="8" transform="rotate(-24 -12 0)"/><ellipse cx="12" cy="0" rx="12" ry="8" transform="rotate(24 12 0)"/><circle r="6"/>`) : '');
    b += gift(332, 588, 74, 52, true) + gift(492, 570, 64, 70, true) + gift(414, 616, 70, 34, false);
    b += heart(449, 633, 0.5);
    // cat with santa hat and cocoa
    const hat = `<path d="M -50 -46 C -46 -106 26 -128 82 -94 C 54 -98 44 -76 50 -46 Z"/><circle cx="84" cy="-92" r="13"/><rect x="-60" y="-56" width="120" height="24" rx="12"/>`;
    const cocoa = G(0, 98, 0.8, tube('M 24 -48 C 46 -48 46 -16 22 -16', 7, 0.8) + `<path d="M -27 -60 L 27 -60 L 24 -7 Q 23 0 15 0 L -15 0 Q -23 0 -24 -7 Z"/><ellipse cx="0" cy="-60" rx="27" ry="6"/>` +
      `<rect x="-14" y="-70" width="13" height="11" rx="3" transform="rotate(-12 -8 -64)"/><rect x="2" y="-72" width="13" height="11" rx="3" transform="rotate(14 8 -66)"/>` +
      `<path d="M -12 -34 L 12 -34 M -12 -22 L 12 -22" fill="none" ${thin(0.8)}/>`);
    b += critter('cat', 196, 492, 1.04, { arms: 'hold', ears: false, held: cocoa, pawY: 76, pawX: 23, after: hat });
    b += sparkle(300, 330, 9) + sparkle(560, 260, 10) + sparkle(270, 470, 7) + star(560, 400, 9, 15);
    return b;
  }

  function pBath() {
    let b = '';
    // wall tiles
    let gr = '';
    for (let y = 70; y < 600; y += 50) gr += `M 6 ${y} L 594 ${y} `;
    for (let x = 50; x < 600; x += 50) gr += `M ${x} 20 L ${x} 600 `;
    b += tline(gr) + tline('M 6 600 L 594 600');
    // mirror
    b += `<circle cx="300" cy="150" r="64"/><circle cx="300" cy="150" r="52" ${thin()}/>` + tline('M 268 128 L 286 110 M 268 148 L 304 112') + sparkle(330, 176, 8);
    // towel
    b += tube('M 44 176 L 176 176', 6) + `<circle cx="40" cy="176" r="8"/><circle cx="180" cy="176" r="8"/>`;
    b += clipped('M 60 176 L 160 176 L 160 316 L 60 316 Z', tline('M 50 270 L 170 270 M 50 282 L 170 282'));
    b += tline('M 70 316 L 70 328 M 84 316 L 84 328 M 98 316 L 98 328 M 112 316 L 112 328 M 126 316 L 126 328 M 140 316 L 140 328 M 152 316 L 152 328');
    b += `<rect x="54" y="166" width="112" height="22" rx="8"/>`;
    // shelf
    b += `<rect x="412" y="176" width="34" height="56" rx="9"/><rect x="421" y="160" width="16" height="18" rx="3"/>` + tline('M 429 160 L 429 150 L 444 150') + heart(429, 206, 0.5);
    b += `<rect x="454" y="194" width="32" height="38" rx="12"/>`;
    b += leaf(522, 196, 30, -110) + leaf(522, 196, 26, -60) + leaf(522, 196, 24, -150);
    b += `<path d="M 500 200 L 544 200 L 538 232 L 506 232 Z"/>`;
    b += `<rect x="398" y="230" width="164" height="12" rx="5"/><path d="M 414 242 L 414 262 L 430 242 Z"/><path d="M 546 242 L 546 262 L 530 242 Z"/>`;
    // floating bubbles
    const bub = (x, y, r) => `<circle cx="${x}" cy="${y}" r="${r}"/>` + tline(`M ${x - r * 0.55} ${y - r * 0.15} Q ${x - r * 0.5} ${y - r * 0.5} ${x - r * 0.15} ${y - r * 0.55}`);
    for (const [x, y, r] of [[120, 384, 16], [90, 430, 9], [200, 296, 12], [160, 250, 8], [420, 330, 14], [480, 300, 9], [530, 390, 18], [390, 280, 8], [230, 360, 9], [560, 320, 8]]) b += bub(x, y, r);
    // mat
    b += `<rect x="186" y="696" width="228" height="62" rx="24"/><rect x="200" y="708" width="200" height="38" rx="16" ${thin()}/>`;
    b += tline('M 186 712 L 174 712 M 186 727 L 172 727 M 186 742 L 174 742 M 414 712 L 426 712 M 414 727 L 428 727 M 414 742 L 426 742');
    // tub feet, cat, foam, tub
    const foot = `<path d="M -16 0 Q -22 24 -6 28 L 6 28 Q 22 24 16 0 Z"/>`;
    b += G(150, 630, 1, foot) + G(450, 630, 1, foot);
    const foam = `<circle cx="0" cy="-66" r="14"/><circle cx="-17" cy="-56" r="11"/><circle cx="17" cy="-58" r="12"/><circle cx="2" cy="-82" r="10"/>`;
    b += critter('cat', 300, 414, 1.0, { body: false, eyes: 'happy', mouth: 'open', after: foam });
    for (const [x, y, r] of [[104, 448, 20], [142, 440, 24], [184, 452, 20], [226, 444, 26], [268, 454, 20], [330, 452, 22], [372, 442, 26], [414, 452, 20], [452, 444, 22], [492, 450, 18]]) b += `<circle cx="${x}" cy="${y}" r="${r}"/>`;
    b += `<path d="M 78 470 L 522 470 L 512 556 Q 498 640 418 640 L 182 640 Q 102 640 88 556 Z"/>`;
    b += heart(300, 556, 1.2) + sparkle(220, 590, 8) + sparkle(380, 590, 8);
    b += `<rect x="66" y="456" width="468" height="22" rx="11"/>`;
    b += `<ellipse cx="190" cy="460" rx="17" ry="11"/><ellipse cx="410" cy="460" rx="17" ry="11"/>`;
    b += duck(484, 436, 0.85, true);
    return b;
  }

  function pSweets() {
    let b = '';
    b += cupcake(300, 560, 2.7, true);
    b += donut(112, 128, 1.75, 10) + iceCream(300, 128, 1.45, 2) + lollipop(488, 104, 1.35, 12);
    b += candy(112, 318, 1.55, -18) + macaron(488, 292, 1.55, 8) + macaron(488, 342, 1.55, 8);
    b += cupcake(104, 574, 1.45) + donut(492, 508, 1.6, -14);
    b += cherries(112, 718, 1.6, -8) + cookie(300, 696, 1.55, 20) + iceCream(490, 662, 1.2, 1, 10);
    for (const [x, y, s, r] of [[206, 236, 0.85, -12], [394, 236, 0.8, 14], [196, 640, 0.75, 10], [404, 636, 0.8, -8], [210, 760, 0.6, 0], [392, 764, 0.6, 0]]) b += heart(x, y, s, r);
    for (const [x, y, r] of [[208, 52, 9], [396, 50, 10], [40, 220, 8], [565, 210, 9], [42, 430, 8], [565, 420, 8], [560, 760, 9], [40, 620, 7], [300, 770, 8]]) b += sparkle(x, y, r);
    b += star(564, 600, 9) + star(40, 520, 9, 10);
    return b;
  }

  function wrap(content) {
    const mask = 'M -10 -10 H 610 V 810 H -10 Z M 46 20 H 554 A 26 26 0 0 1 580 46 V 754 A 26 26 0 0 1 554 780 H 46 A 26 26 0 0 1 20 754 V 46 A 26 26 0 0 1 46 20 Z';
    return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${VBW} ${VBH}" width="${VBW}" height="${VBH}">` +
      `<rect x="-10" y="-10" width="620" height="820" fill="#fff"/>` +
      `<g fill="#fff" stroke="${INK}" stroke-width="${LW}" stroke-linecap="round" stroke-linejoin="round">${content}</g>` +
      `<path d="${mask}" fill="#fff" fill-rule="evenodd"/>` +
      `<rect x="20" y="20" width="560" height="760" rx="26" fill="none" stroke="${INK}" stroke-width="5"/></svg>`;
  }

  const defs = [
    ['capa', 'Capa', pCover],
    ['cafe-da-manha', 'Café da manhã', pBreakfast],
    ['piquenique', 'Piquenique', pPicnic],
    ['hora-de-dormir', 'Hora de dormir', pBedtime],
    ['cafeteria', 'Cafeteria', pCafeShop],
    ['jardim', 'Jardim', pGarden],
    ['dia-de-chuva', 'Dia de chuva', pRain],
    ['praia', 'Praia', pBeach],
    ['natal', 'Natal', pXmas],
    ['banho', 'Banho de espuma', pBath],
    ['doces', 'Doces', pSweets],
  ];
  const pages = defs.map(([id, title, fn]) => { uidN = 0; return { id, title, svg: wrap(fn()) }; });
  window.DF_ART = { pages, VBW, VBH, INK };
})();

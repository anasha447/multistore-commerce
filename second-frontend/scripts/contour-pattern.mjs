// Builds public/flight/contour-pattern.webp from the brand's own contour drawing
// (scripts/assets/contour-pattern-original.webp), so that it repeats without a break.
//
// The drawing is one band of contour lines that climbs as it runs to the right: it leaves the right edge about 150px
// higher than it enters on the left. Set side by side as it is, every copy starts a step lower than the last one ended,
// which is the break that showed. So each next copy is set 150px higher (the drawing repeats top to bottom, so it wraps)
// and the band runs on through every join. Four copies climb exactly one drawing height (4 x 150 = 600), so the four
// together repeat in both directions: the tile is 7200x600.
//
// The drawing is not redrawn. Only in a narrow strip on each join (where its right edge meets its left edge, and where
// its bottom edge meets its top edge) are the lines redrawn so that they run on:
//   - in every column of each side, the lines are counted, which gives a level that rises by one at each line (as the
//     height does on a contour map);
//   - each side's level is carried a little past the join, and across the strip one side's level is eased into the
//     other's (as an angle, so the count may differ by whole lines);
//   - the lines are drawn back where the level is a whole number, with the drawing's own stroke, and faded into the
//     untouched drawing at the edges of the strip.
// A line on one side so always runs on into a line on the other; where one side has more lines, two meet in a fork.
//
//   node scripts/contour-pattern.mjs
import sharp from "sharp";

const SRC = "scripts/assets/contour-pattern-original.webp";
const OUT = "public/flight/contour-pattern.webp";
const W = 1800;
const H = 600;
const RISE = 150;
const COPIES = H / RISE;
const KY = 70; // half height of the strip on the bottom/top join
const KX = 160; // half width of the strip on the right/left join
const FADE = 14; // the redrawn lines fade into the drawing over this many pixels at the strip's edges
const SPACING = 24; // assumed line spacing where a column has too few lines to tell
const TAU = Math.PI * 2;

const { data } = await sharp(SRC).resize(W, H, { fit: "fill" }).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
const src = new Float32Array(W * H);
for (let i = 0; i < W * H; i++) src[i] = data[i * 4 + 3] / 255;

const smooth = (t) => (t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t));
const wrapHalf = (v) => v - Math.round(v);

/** Line centres along one column of `n` samples. */
function crossings(get, n) {
  const out = [];
  let start = -1;
  for (let i = 0; i <= n; i++) {
    const on = i < n && get(i) > 0.25;
    if (on && start < 0) start = i;
    if (!on && start >= 0) {
      let s = 0;
      let m = 0;
      for (let k = start; k < i; k++) {
        s += get(k) * k;
        m += get(k);
      }
      out.push(s / m);
      start = -1;
    }
  }
  return out;
}

/**
 * The level along a column from its line centres: k at the k-th line, straight between. Past the outermost lines it
 * goes on for half a spacing only (so no line is made up there), unless `low` / `high` say to carry it on: that is
 * done only towards a join that this side's lines reach.
 */
function level(cs, y, { low = false, high = false } = {}) {
  if (cs.length === 0) return null;
  const first = Math.max(8, cs.length > 1 ? cs[1] - cs[0] : SPACING);
  const last = Math.max(8, cs.length > 1 ? cs[cs.length - 1] - cs[cs.length - 2] : SPACING);
  if (y <= cs[0]) {
    const h = (y - cs[0]) / first;
    return low || h > -0.45 ? h : null;
  }
  if (y >= cs[cs.length - 1]) {
    const h = (y - cs[cs.length - 1]) / last;
    return high || h < 0.45 ? cs.length - 1 + h : null;
  }
  let k = 0;
  while (cs[k + 1] < y) k++;
  return k + (y - cs[k]) / (cs[k + 1] - cs[k]);
}

/** Box blur, radius rx across columns and ry down rows. */
function blur(f, rows, cols, rx, ry) {
  const tmp = new Float32Array(rows * cols);
  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      let s = 0;
      let n = 0;
      for (let k = -rx; k <= rx; k++) {
        const cc = c + k;
        if (cc < 0 || cc >= cols) continue;
        s += f[r * cols + cc];
        n++;
      }
      tmp[r * cols + c] = s / n;
    }
  }
  const out = new Float32Array(rows * cols);
  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      let s = 0;
      let n = 0;
      for (let k = -ry; k <= ry; k++) {
        const rr = r + k;
        if (rr < 0 || rr >= rows) continue;
        s += tmp[rr * cols + c];
        n++;
      }
      out[r * cols + c] = s / n;
    }
  }
  return out;
}

/** How much a side still counts at a level `h` past its outermost line at `edge` (in lines): fades out over 2 lines. */
const beyond = (h, edge) => 1 - smooth((Math.abs(h - edge) - 0.45) / 2);

/** Spacing of the lines next to one end of a column. */
const endSpacing = (cs, atEnd) =>
  cs.length > 1 ? (atEnd ? cs[cs.length - 1] - cs[cs.length - 2] : cs[1] - cs[0]) : SPACING;

/** Draws the lines of a level field (rows x cols, as angles) with the drawing's stroke: solid to 1.1px, soft to 2.1px. */
function draw(re0, im0, rows, cols) {
  // soften the field a little, mostly across columns, where neighbouring columns may count their lines differently
  const re = blur(blur(re0, rows, cols, 4, 1), rows, cols, 4, 1);
  const im = blur(blur(im0, rows, cols, 4, 1), rows, cols, 4, 1);
  const ang = new Float32Array(rows * cols);
  const mag = new Float32Array(rows * cols);
  for (let i = 0; i < rows * cols; i++) {
    ang[i] = Math.atan2(im[i], re[i]) / TAU;
    mag[i] = Math.hypot(re[i], im[i]);
  }
  const out = new Float32Array(rows * cols);
  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      const i = r * cols + c;
      const gentler = (p, q) => (Math.abs(p) < Math.abs(q) ? p : q);
      const gx = gentler(
        wrapHalf(ang[r * cols + Math.min(cols - 1, c + 1)] - ang[i]),
        wrapHalf(ang[i] - ang[r * cols + Math.max(0, c - 1)]),
      );
      const gy = gentler(
        wrapHalf(ang[Math.min(rows - 1, r + 1) * cols + c] - ang[i]),
        wrapHalf(ang[i] - ang[Math.max(0, r - 1) * cols + c]),
      );
      const g = Math.hypot(gx, gy);
      if (g < 1e-4 || g > 0.3 || mag[i] < 0.02) continue;
      const d = Math.abs(wrapHalf(ang[i])) / g;
      // where only a fading side still has a line, the line fades with it rather than stopping
      out[i] = Math.max(0, Math.min(1, 2.1 - d)) * smooth(mag[i] / 0.5);
    }
  }
  return out;
}

const img = Float32Array.from(src);

// --- bottom edge onto top edge. The strip is rows H-KY..H-1 (side A, the bottom) then 0..KY-1 (side B, the top);
// the join is at strip row KY. Each side's lines are counted over twice the strip, so its window's far end is
// outside what is redrawn.
{
  const rows = KY * 2;
  const srcRow = (r) => (r < KY ? H - KY + r : r - KY);
  const re = new Float32Array(rows * W);
  const im = new Float32Array(rows * W);
  for (let c = 0; c < W; c++) {
    // side A: source rows H-2KY..H-1, which are strip rows -KY..KY-1
    const a = crossings((k) => img[(H - 2 * KY + k) * W + c], 2 * KY).map((v) => v - KY);
    // side B: source rows 0..2KY-1, which are strip rows KY..3KY-1
    const b = crossings((k) => img[k * W + c], 2 * KY).map((v) => v + KY);
    for (let r = 0; r < rows; r++) {
      const t = smooth((r - KY * 0.35) / (KY * 1.3));
      // each side is carried on towards the join, fading over two lines past its last line
      const ha = level(a, r, { high: true });
      const hb = level(b, r, { low: true });
      const i = r * W + c;
      if (ha !== null) {
        const w = (1 - t) * (ha > a.length - 1 ? beyond(ha, a.length - 1) : 1);
        re[i] += w * Math.cos(TAU * ha);
        im[i] += w * Math.sin(TAU * ha);
      }
      if (hb !== null) {
        const w = t * (hb < 0 ? beyond(hb, 0) : 1);
        re[i] += w * Math.cos(TAU * hb);
        im[i] += w * Math.sin(TAU * hb);
      }
    }
  }
  const drawn = draw(re, im, rows, W);
  for (let r = 0; r < rows; r++) {
    const m = smooth(Math.min(r, rows - 1 - r) / FADE);
    for (let c = 0; c < W; c++) {
      const i = srcRow(r) * W + c;
      img[i] = img[i] * (1 - m) + drawn[r * W + c] * m;
    }
  }
}

// --- right edge onto the left edge of the next copy (RISE higher). Worked on a transposed strip: its rows are the
// columns W-KX..W-1 (side A) then 0..KX-1 (side B), and in it the lines are counted along each source row's
// perpendicular, i.e. down each source column. So it is built column by column instead.
{
  const cols = KX * 2;
  const srcCol = (c) => (c < KX ? W - KX + c : c - KX);
  const srcRowOf = (c, y) => (c < KX ? y : (y + RISE) % H); // side B is the next copy, RISE higher
  const re = new Float32Array(H * cols);
  const im = new Float32Array(H * cols);
  const ROLL = 290; // count from a row where the band is not, so the count runs through the band in one piece
  for (const side of [0, 1]) {
    // each side's own columns give its level; it is carried on into the other side's columns as it is at its last
    // column, moved on by how fast it changes along the row there
    const own = side === 0 ? [0, KX] : [KX, cols];
    const fields = [];
    for (let c = own[0]; c < own[1]; c++) {
      const cs = crossings((k) => img[srcRowOf(c, (k + ROLL) % H) * W + srcCol(c)], H);
      fields[c] = Float32Array.from({ length: H }, (_, k) => level(cs, k) ?? NaN);
    }
    const edge = side === 0 ? own[1] - 1 : own[0];
    const back = side === 0 ? edge - 12 : edge + 12;
    for (let c = 0; c < cols; c++) {
      const t = smooth((c - KX * 0.5) / KX);
      const w = side === 0 ? 1 - t : t;
      if (w <= 0) continue;
      for (let k = 0; k < H; k++) {
        let h;
        if (fields[c]) h = fields[c][k];
        else {
          const slope = wrapHalf(fields[edge][k] - fields[back][k]) / (edge - back);
          h = fields[edge][k] + slope * (c - edge);
        }
        if (Number.isNaN(h)) continue;
        const y = (k + ROLL) % H;
        re[y * cols + c] += w * Math.cos(TAU * h);
        im[y * cols + c] += w * Math.sin(TAU * h);
      }
    }
  }
  const drawn = draw(re, im, H, cols);
  for (let c = 0; c < cols; c++) {
    const m = smooth(Math.min(c, cols - 1 - c) / FADE);
    for (let y = 0; y < H; y++) {
      const i = srcRowOf(c, y) * W + srcCol(c);
      img[i] = img[i] * (1 - m) + drawn[y * cols + c] * m;
    }
  }
}

// --- four copies, each RISE higher than the one before
const TW = W * COPIES;
const out = Buffer.alloc(TW * H * 4);
for (let c = 0; c < COPIES; c++) {
  for (let y = 0; y < H; y++) {
    const sy = (y + c * RISE) % H;
    for (let x = 0; x < W; x++) {
      const o = (y * TW + c * W + x) * 4;
      out[o] = 238;
      out[o + 1] = 242;
      out[o + 2] = 245;
      out[o + 3] = Math.round(255 * Math.max(0, Math.min(1, img[sy * W + x])));
    }
  }
}
await sharp(out, { raw: { width: TW, height: H, channels: 4 } }).webp({ quality: 80, alphaQuality: 75, effort: 6 }).toFile(OUT);
console.log(`${OUT} ${TW}x${H}`);

// Draws public/flight/contour-pattern.webp: the brand's ridge lines as a tile that repeats without seams.
//
// The lines are the level sets of g(x, y) = N·y/H + warp(x, y). Every wave in warp turns a whole number of times
// across the tile, and g grows by exactly N lines from the top edge to the bottom one, so the right edge meets the
// left and the bottom meets the top: the tile can repeat in both directions, and a drift of one tile loops cleanly.
// The tile is 2:1, so a drift of (w, -w/2) is exactly one tile.
//
//   node scripts/contour-pattern.mjs
import sharp from "sharp";

const W = 1800;
const H = 900;
const N = 22; // lines from top to bottom
const LINE = 2.8; // px
const TAU = Math.PI * 2;

// ridges: long swells, a few sharper peaks (|sin| makes the crease of a summit), and small ripples
function warp(x, y) {
  const u = x / W;
  const v = y / H;
  return (
    2.6 * Math.sin(TAU * u + 1.3 + 0.7 * Math.sin(TAU * v)) +
    1.3 * Math.sin(TAU * (2 * u + v) + 0.4) -
    2.6 * Math.abs(Math.sin(Math.PI * (2 * u) + 0.5 * Math.sin(TAU * (v + u)))) +
    0.45 * Math.sin(TAU * (4 * u - v) + 2.1)
  );
}

const g = (x, y) => (N * y) / H + warp(x, y);

const px = Buffer.alloc(W * H * 4);
for (let y = 0; y < H; y++) {
  for (let x = 0; x < W; x++) {
    const v = g(x, y);
    const gx = (g(x + 0.5, y) - g(x - 0.5, y));
    const gy = (g(x, y + 0.5) - g(x, y - 0.5));
    const grad = Math.hypot(gx, gy) || 1e-6;
    const d = Math.abs(v - Math.round(v)) / grad; // distance to the nearest line, in px
    const a = Math.min(1, Math.max(0, LINE / 2 + 0.5 - d));
    const i = (y * W + x) * 4;
    px[i] = 238;
    px[i + 1] = 242;
    px[i + 2] = 245;
    px[i + 3] = Math.round(a * 255);
  }
}

await sharp(px, { raw: { width: W, height: H, channels: 4 } })
  .webp({ quality: 90, alphaQuality: 90 })
  .toFile("public/flight/contour-pattern.webp");
console.log(`public/flight/contour-pattern.webp ${W}x${H}, ${N} lines`);

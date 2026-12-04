// The founder's signature, drawn as if by hand. The signature is a scan, so there are no pen strokes to replay;
// public/flight/signature-path.png carries, for every ink pixel, when the pen reaches it (red and green: the time,
// 0..65535; blue: the ink's opacity). The time runs along the strokes from the foot of the A, then right, the dot
// last. The pen draws it in the brand orange, a bright tip leading the line.

const MAP = "/flight/signature-path.png";
const INK: [number, number, number] = [255, 107, 26];
const DURATION = 2600;

export interface SignaturePen {
  /** draw it from the A; does nothing if it is already drawing or drawn */
  play(): void;
  /** wipe it, ready to be drawn again */
  reset(): void;
  destroy(): void;
}

export function createSignaturePen(canvas: HTMLCanvasElement): SignaturePen {
  const ctx = canvas.getContext("2d");
  let order: Uint32Array | null = null; // ink pixels, earliest first
  let times: Float32Array | null = null; // their times, 0..1
  let alphas: Uint8Array | null = null;
  let out: ImageData | null = null;
  let state: "idle" | "drawing" | "done" = "idle";
  let wanted = false;
  let raf = 0;
  let dead = false;

  const img = new Image();
  img.decoding = "async";
  img.src = MAP;
  img.onload = () => {
    if (dead || !ctx) return;
    const { naturalWidth: w, naturalHeight: h } = img;
    canvas.width = w;
    canvas.height = h;
    ctx.drawImage(img, 0, 0);
    const px = ctx.getImageData(0, 0, w, h).data;
    ctx.clearRect(0, 0, w, h);
    const idx: number[] = [];
    const t = new Float32Array(w * h);
    for (let i = 0; i < w * h; i++) {
      const a = px[i * 4 + 2];
      if (a <= 8) continue;
      t[i] = ((px[i * 4] << 8) | px[i * 4 + 1]) / 65535;
      idx.push(i);
    }
    idx.sort((a, b) => t[a] - t[b]);
    order = Uint32Array.from(idx);
    times = Float32Array.from(idx, (i) => t[i]);
    alphas = Uint8Array.from(idx, (i) => px[i * 4 + 2]);
    out = ctx.createImageData(w, h);
    if (wanted) play();
  };

  function draw(upTo: number, from: number, now: number) {
    if (!ctx || !order || !times || !alphas || !out) return from;
    const d = out.data;
    let k = from;
    while (k < order.length && times[k] <= now) {
      const i = order[k] * 4;
      d[i] = INK[0];
      d[i + 1] = INK[1];
      d[i + 2] = INK[2];
      d[i + 3] = alphas[k];
      k++;
    }
    ctx.putImageData(out, 0, 0);
    // the pen tip: a warm glow where the line is being drawn
    if (k > 0 && k < order.length && upTo < 1) {
      const p = order[k - 1];
      const x = p % canvas.width;
      const y = (p / canvas.width) | 0;
      const g = ctx.createRadialGradient(x, y, 0, x, y, 22);
      g.addColorStop(0, "rgba(255, 236, 214, 0.95)");
      g.addColorStop(0.25, "rgba(255, 140, 60, 0.55)");
      g.addColorStop(1, "rgba(255, 107, 26, 0)");
      ctx.globalCompositeOperation = "lighter";
      ctx.fillStyle = g;
      ctx.fillRect(x - 22, y - 22, 44, 44);
      ctx.globalCompositeOperation = "source-over";
    }
    return k;
  }

  function play() {
    wanted = true;
    if (state !== "idle" || !order) return;
    state = "drawing";
    const start = performance.now();
    let k = 0;
    const step = (now: number) => {
      const u = Math.min(1, (now - start) / DURATION);
      // a hand starts deliberately, keeps its pace, and flicks off the end
      const e = u < 0.12 ? (u / 0.12) ** 2 * 0.08 : 0.08 + ((u - 0.12) / 0.88) * 0.92;
      k = draw(u, k, e);
      if (u < 1) raf = requestAnimationFrame(step);
      else state = "done";
    };
    raf = requestAnimationFrame(step);
  }

  function reset() {
    wanted = false;
    cancelAnimationFrame(raf);
    state = "idle";
    if (out) out.data.fill(0);
    ctx?.clearRect(0, 0, canvas.width, canvas.height);
  }

  return {
    play,
    reset,
    destroy() {
      dead = true;
      cancelAnimationFrame(raf);
    },
  };
}

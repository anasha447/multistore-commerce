// The Adventure Dose campaign, drawn in one WebGL pass (three.js, browser only). The reference (landonorris.com) was
// studied for how the hero moves, not copied; every picture, colour and word here is ours.
//
// One camera over one world. The world is the mountain photo (its pixels, y down); every other picture is laid into it
// at the spot measured from the photos, so the camera can pull back from the face to the full figure to the mountain
// without a jump:
//   scene 1  the face on the dark field with thin topographic lines. It opens with the helmet on; a second later it
//            lifts off, the face rests 5 s, the helmet comes back down, rests 5 s, and so on. The edge that moves is a
//            mountain ridge with contour lines trailing it in orange, like the brand's topographic pattern. The cursor (or, when the hand rests, an idle sweep) trades face and helmet where it passes.
//   scene 2  scroll: the helmet clears, the camera pulls back, the full figure appears below the portrait's chest and
//            the portrait lets go once the camera is far enough back.
//   scene 3  the dark field gives way to the mountain, arriving through contour bands with an orange edge.
//   scene 4  the cut-out figure hands over to the photo of him standing on the rock.
// `setProgress(0..1)` is the scroll position; everything else runs on its own clock.
import {
  Color,
  HalfFloatType,
  LinearFilter,
  LinearMipmapLinearFilter,
  Mesh,
  OrthographicCamera,
  PlaneGeometry,
  RGBAFormat,
  Scene,
  ShaderMaterial,
  SRGBColorSpace,
  Texture,
  TextureLoader,
  Vector2,
  Vector3,
  Vector4,
  WebGLRenderer,
  WebGLRenderTarget,
} from "three";

export const CAMPAIGN_ASSETS = {
  /** hero-face.png.webp with the studio wall cut out (alpha). */
  face: "/assets/hero-face-cutout.webp",
  /** scene-founder-wide.png.webp with the studio wall cut out (alpha). */
  wide: "/assets/founder-wide-cutout.webp",
  /** helmet front side.webp without its backdrop and pedestal (alpha). */
  helmet: "/assets/helmet-cutout.webp",
  /** new bg.webp (2752 x 1536) with the generator's corner mark painted out. */
  mountain: "/assets/scene-mountain-dawn.webp",
};

const COLORS = {
  field: "#14171C", // --bg-page (dark)
  glow: "#242B33", // --bg-raised (dark): the light behind the head
  line: "#9AA7B5", // --text-secondary (dark), thin and faint
  accent: "#FF6B1A", // --accent: the helmet's orange contour lines
};

const LOOK = {
  lineAlpha: 0.2,
  trailLineAlpha: 0.5,
  /** Line weight in device pixels: thin. */
  lineWidth: 1.0,
  /** Contour lines per unit of field height, field scale, drift speed. */
  detail: 2.6,
  scale: 1.25,
  speed: 0.035,
  /** Slow warp of the field, and the slope that makes lines run left to right like ridges. */
  warp: 0.45,
  slope: 0.55,
  /** Cursor bump (reference: intensity 0.15, scale 3, bounce -0.75), pushed by the pointer's speed. */
  cursorIntensity: 0.14,
  cursorScale: 2.6,
  cursorBounce: -0.6,
  /** Intro: how magnified the lines start, and how long they take to settle. */
  revealSize: 6,
  revealSeconds: 1.4,
  /** Scene 1: the portrait's height as a share of the screen (desktop); how far it and the helmet follow the hand. */
  faceHeight: 0.94,
  parallax: 0.006,
  helmetTilt: 0.022,
  /** The light behind the head: radius in scene-1 screen heights, and strength. */
  glowRadius: 0.75,
  glowStrength: 1,
};

/**
 * Helmet on, helmet off: the hero opens with it on and starts lifting it `first` seconds after the scene appears; each
 * state then rests `hold` seconds after its change, which takes `change` seconds.
 */
const SWAP = { first: 1, hold: 5, change: 1.6 };
/** The idle cursor: after the hand rests this long, it sweeps the face (one leg), then pauses. */
const IDLE = { after: 2.2, leg: 2.5, pause: 3 };
const TRAIL = { fade: 1.8, radius: 0.085, flow: 0.04, spread: 0.9, threshold: 0.1 };
const MAX_PIXEL_RATIO = 1.5;

// ---------- where everything sits, in world units: the mountain photo scaled to 1280 wide (measured from the photos)
const WORLD = {
  width: 1280,
  height: (1280 * 1536) / 2752,
  /** The usable width (all of it: the generator mark is painted out). */
  usableWidth: 1280,
};
/** Where he stands: on the flat slab in the middle of the dawn photo, soles on its top face (y 563), centred, 410 tall
 *  so his head sits against the lit peaks. */
const FIGURE = { top: 153, bottom: 563, x: 640 };
/** The full-figure cut-out (720 x 1280), scaled 0.356 so its crown and soles land there. It stays to the end at full
 *  opacity: the last frame is him standing on the slab. */
const WIDE_RECT = new Vector4(509.98, 135.55, 256.47, 455.95);
/** The chest-up portrait (1664 x 1535), scaled 0.0604 so hair, ears and eyes land on the full figure's. */
const FACE_RECT = new Vector4(590.07, 150.6, 100.47, 92.68);
const FACE_ASPECT = 1664 / 1535;
/** The eyes in the world, and the head's width (ear to ear). */
const EYES = { x: 640.2, y: 188.9, headWidth: 45.6 };
// The helmet photo on the portrait, in portrait UV (0..1, y down): its top-left corner and size. The helmet is 0.64 of
// its (square) photo wide and runs from 0.077 to 0.88 of its height. It is drawn from just above the hair (portrait
// y 40 of 1535) to below the chin (y 1215), so the chin bar covers the beard: 1.23 x the head's width, eyes in the visor.
const HELMET_ON_FACE = new Vector4(0.0578, -0.0473, 0.8794, 0.9533);

/**
 * Scroll stages (0..1 of the pinned scroll), overlapping so one picture is always handing over to the next:
 * the full figure slides in under the portrait as soon as the camera moves (his body appears below the chest), the
 * portrait lets go only once the camera is far enough back for the smaller full-figure photo to stay sharp, the
 * mountain arrives around him while the camera still pulls back, and he stays standing on the rock as it settles.
 */
const STAGE = {
  helmetOut: [0.06, 0.16],
  wideIn: [0.1, 0.2],
  faceOut: [0.22, 0.4],
  mountain: [0.48, 0.76],
  /** Camera keyframes: hold on the face, pull back to the figure, pull back to the mountain, hold. */
  camera: [0, 0.1, 0.5, 0.82, 1],
};

const VERTEX = /* glsl */ `
varying vec2 vUv;
void main() { vUv = uv; gl_Position = vec4(position.xy, 0.0, 1.0); }
`;

// The trail: last frame carried along a slow swirl, spread a little (organic edges), faded, plus a new stroke.
const TRAIL_FRAGMENT = /* glsl */ `
varying vec2 vUv;
uniform sampler2D tPrev;
uniform vec2 uTexel;
uniform vec2 uFrom;
uniform vec2 uTo;
uniform float uAspect;
uniform float uRadius;
uniform float uStrength;
uniform float uKeep;
uniform float uTime;
uniform float uDt;
uniform float uFlow;
uniform float uSpread;
float segment(vec2 p, vec2 a, vec2 b) {
  vec2 pa = p - a, ba = b - a;
  float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
  return length(pa - ba * h);
}
vec2 swirl(vec2 p, float t) {
  return vec2(sin(p.y * 5.0 + t * 0.7) + 0.5 * sin(p.y * 11.0 - t * 0.4),
              cos(p.x * 6.0 - t * 0.6) + 0.5 * cos(p.x * 13.0 + t * 0.5));
}
void main() {
  vec2 s = vec2(uAspect, 1.0);
  vec2 p = vUv - swirl(vUv * s, uTime) * uFlow * uDt / s;
  float c = texture2D(tPrev, p).r;
  float n = texture2D(tPrev, p + vec2(uTexel.x, 0.0)).r + texture2D(tPrev, p - vec2(uTexel.x, 0.0)).r
          + texture2D(tPrev, p + vec2(0.0, uTexel.y)).r + texture2D(tPrev, p - vec2(0.0, uTexel.y)).r;
  float prev = mix(c, max(c, n * 0.25), 1.0 - exp(-uSpread * uDt)) * uKeep;
  float d = segment(vUv * s, uFrom * s, uTo * s);
  gl_FragColor = vec4(min(1.0, prev + exp(-(d * d) / (uRadius * uRadius)) * uStrength), 0.0, 0.0, 1.0);
}
`;

// 3D simplex noise by Ian McEwan and Stefan Gustavson (Ashima Arts, MIT licence), webgl-noise.
const SIMPLEX = /* glsl */ `
vec3 mod289(vec3 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
vec4 mod289(vec4 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
vec4 permute(vec4 x) { return mod289(((x * 34.0) + 10.0) * x); }
vec4 taylorInvSqrt(vec4 r) { return 1.79284291400159 - 0.85373472095314 * r; }
float snoise(vec3 v) {
  const vec2 C = vec2(1.0 / 6.0, 1.0 / 3.0);
  const vec4 D = vec4(0.0, 0.5, 1.0, 2.0);
  vec3 i = floor(v + dot(v, C.yyy));
  vec3 x0 = v - i + dot(i, C.xxx);
  vec3 g = step(x0.yzx, x0.xyz);
  vec3 l = 1.0 - g;
  vec3 i1 = min(g.xyz, l.zxy);
  vec3 i2 = max(g.xyz, l.zxy);
  vec3 x1 = x0 - i1 + C.xxx;
  vec3 x2 = x0 - i2 + C.yyy;
  vec3 x3 = x0 - D.yyy;
  i = mod289(i);
  vec4 p = permute(permute(permute(i.z + vec4(0.0, i1.z, i2.z, 1.0)) + i.y + vec4(0.0, i1.y, i2.y, 1.0))
         + i.x + vec4(0.0, i1.x, i2.x, 1.0));
  float n_ = 0.142857142857;
  vec3 ns = n_ * D.wyz - D.xzx;
  vec4 j = p - 49.0 * floor(p * ns.z * ns.z);
  vec4 x_ = floor(j * ns.z);
  vec4 y_ = floor(j - 7.0 * x_);
  vec4 x = x_ * ns.x + ns.yyyy;
  vec4 y = y_ * ns.x + ns.yyyy;
  vec4 h = 1.0 - abs(x) - abs(y);
  vec4 b0 = vec4(x.xy, y.xy);
  vec4 b1 = vec4(x.zw, y.zw);
  vec4 s0 = floor(b0) * 2.0 + 1.0;
  vec4 s1 = floor(b1) * 2.0 + 1.0;
  vec4 sh = -step(h, vec4(0.0));
  vec4 a0 = b0.xzyw + s0.xzyw * sh.xxyy;
  vec4 a1 = b1.xzyw + s1.xzyw * sh.zzww;
  vec3 p0 = vec3(a0.xy, h.x);
  vec3 p1 = vec3(a0.zw, h.y);
  vec3 p2 = vec3(a1.xy, h.z);
  vec3 p3 = vec3(a1.zw, h.w);
  vec4 norm = taylorInvSqrt(vec4(dot(p0, p0), dot(p1, p1), dot(p2, p2), dot(p3, p3)));
  p0 *= norm.x; p1 *= norm.y; p2 *= norm.z; p3 *= norm.w;
  vec4 m = max(0.5 - vec4(dot(x0, x0), dot(x1, x1), dot(x2, x2), dot(x3, x3)), 0.0);
  m = m * m;
  return 105.0 * dot(m * m, vec4(dot(p0, x0), dot(p1, x1), dot(p2, x2), dot(p3, x3)));
}
`;

const FRAGMENT = /* glsl */ `
varying vec2 vUv;
uniform float uTime;
uniform float uAspect;
uniform float uReveal;
uniform float uPace;
uniform vec2 uMouse;
uniform vec2 uLook;
uniform vec3 uCam;
uniform float uV0;
uniform vec2 uWorld;
uniform sampler2D tTrail;
uniform sampler2D tFace;
uniform sampler2D tWide;
uniform sampler2D tHelmet;
uniform sampler2D tMountain;
uniform vec4 uFaceRect;
uniform vec4 uWideRect;
uniform vec4 uHelmetRect;
uniform vec2 uEyes;
uniform float uLineWidth;
uniform float uLineAlpha;
uniform float uTrailLineAlpha;
uniform float uDetail;
uniform float uScale;
uniform float uSpeed;
uniform float uWarp;
uniform float uSlope;
uniform float uCursorIntensity;
uniform float uCursorScale;
uniform float uCursorBounce;
uniform float uRevealSize;
uniform float uParallax;
uniform float uHelmetTilt;
uniform float uThreshold;
uniform float uSwap;
uniform float uSwapMoving;
uniform float uHelmetMix;
uniform float uWideIn;
uniform float uFaceKeep;
uniform float uMountainMix;
uniform vec4 uFeet;
uniform float uGlowRadius;
uniform float uGlowStrength;
uniform vec3 uField;
uniform vec3 uGlow;
uniform vec3 uLine;
uniform vec3 uAccent;
${SIMPLEX}
float inside(vec2 uv) { return step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y) * step(uv.y, 1.0); }
void main() {
  // screen in screen-height units, origin bottom-left; the world (mountain-photo pixels, y down) under this pixel
  vec2 p = vec2(vUv.x * uAspect, vUv.y);
  vec2 world = uCam.xy + vec2((vUv.x - 0.5) * uAspect, 0.5 - vUv.y) * uCam.z;
  float zoom = uCam.z / uV0;
  float t = uTime * uSpeed;

  // ---- topographic lines: one slow noise field, warped, nudged by the cursor, pulled back a little with the camera
  float settle = 1.0 - uReveal;
  vec2 c0 = vec2(uAspect * 0.5, 0.5);
  vec2 q = c0 + (p - c0) * pow(zoom, 0.35) / (1.0 + uRevealSize * settle * settle);
  vec2 m = vec2(uMouse.x * uAspect, uMouse.y);
  float cursor = clamp(1.0 - distance(m, q) * uCursorScale, uCursorBounce, 1.0) * uPace;
  vec2 s = q * uScale * vec2(0.55, 1.0);
  float w = snoise(vec3(s * 0.7, t * 0.5));
  float h = snoise(vec3(s + w * uWarp + cursor * uCursorIntensity, t)) * 0.5 + 0.5 + q.y * uSlope;
  float v = h * uDetail;
  float f = fract(v);
  float d = min(f, 1.0 - f);
  float fw = max(fwidth(v), 1e-5);
  float line = (1.0 - smoothstep(fw * (uLineWidth * 0.5 - 0.5), fw * (uLineWidth * 0.5 + 0.5), d)) * smoothstep(0.0, 0.5, uReveal);

  // ---- the mountain arrives through contour bands (a slow noise laid on the world), with an orange edge
  vec2 muv = world / uWorld;
  float inWorld = inside(muv);
  float n = snoise(vec3(world / (uWorld.y * 0.25), 7.0)) * 0.5 + 0.5;
  float nw = max(fwidth(n), 1e-5);
  float k = uMountainMix * 1.3 - 0.15;
  float mountain = (1.0 - smoothstep(k - 0.03, k + 0.03, n)) * inWorld;
  float mountainEdge = (1.0 - smoothstep(0.0, nw * 1.5, abs(n - k))) * inWorld * sin(3.14159 * uMountainMix);

  // ---- the founder: the full figure underneath, the chest-up portrait on top; both follow the hand a little in scene 1
  vec2 wf = world - vec2(uLook.x, -uLook.y) * uParallax * uCam.z;
  vec2 fuv = (wf - uFaceRect.xy) / uFaceRect.zw;
  vec2 wuv = (wf - uWideRect.xy) / uWideRect.zw;
  vec4 face = texture2D(tFace, clamp(fuv, 0.0, 1.0));
  face.a *= inside(fuv) * (1.0 - smoothstep(0.86, 1.0, fuv.y)); // the portrait's cut chest fades, never shows an edge
  vec4 wide = texture2D(tWide, clamp(wuv, 0.0, 1.0));
  wide.a *= inside(wuv);
  float fade = smoothstep(0.15, 1.0, uReveal);
  float wideAlpha = wide.a * uWideIn * fade;
  float faceAlpha = face.a * uFaceKeep * fade;

  // ---- the helmet over the face, tilting with the hand like a dome
  vec2 huv = (fuv - uHelmetRect.xy) / uHelmetRect.zw;
  vec2 hd = (huv - vec2(0.5, 0.48)) / vec2(0.32, 0.41);
  float dome = max(0.0, 1.0 - dot(hd, hd));
  huv -= vec2(uLook.x, -uLook.y) * uHelmetTilt * dome;
  vec4 helmet = texture2D(tHelmet, clamp(huv, 0.0, 1.0));
  float helmetAlpha = inside(huv) * helmet.a * smoothstep(0.15, 1.0, uReveal) * uHelmetMix;

  // ---- the trail: where the hand passes, the face and the helmet trade places (scene 1 only)
  float trail = smoothstep(uThreshold, uThreshold + 0.05, texture2D(tTrail, vUv).r) * uHelmetMix;
  // the edge between helmet and face is a mountain ridge while it moves (sharp ridged peaks, drifting slowly), and
  // flattens out as it settles; three contour lines follow it on the helmet's side, the brand's topographic lines
  float edge = mix(-0.15, 1.15, uSwap);
  float ridge = (1.0 - abs(snoise(vec3(huv.x * 2.4, 1.7, uTime * 0.12)))) * 0.65
              + (1.0 - abs(snoise(vec3(huv.x * 6.0, 4.1, uTime * 0.2)))) * 0.35;
  float wave = (ridge - 0.62) * 0.11 * uSwapMoving + snoise(vec3(huv.x * 5.0, uTime * 0.4, 3.0)) * 0.012;
  float onHead = 1.0 - smoothstep(edge - 0.018, edge + 0.018, huv.y + wave);
  float show = mix(onHead, 1.0 - onHead, trail);
  float scan = 1.0 - smoothstep(0.0, 0.006, abs(huv.y + wave - edge));
  for (int k = 1; k <= 3; k++) {
    float fk = float(k);
    float dk = huv.y + wave * (1.0 + 0.45 * fk) - edge + 0.04 * fk;
    scan += (1.0 - smoothstep(0.0, 0.0035, abs(dk))) * (0.75 - 0.2 * fk);
  }
  scan = min(scan, 1.0) * helmetAlpha * uSwapMoving * (1.0 - trail);

  // ---- compose
  float glow = 1.0 - smoothstep(0.0, uGlowRadius * uV0, distance(world, uEyes));
  vec3 col = mix(uField, uGlow, glow * glow * uGlowStrength * smoothstep(0.15, 1.0, uReveal));
  col = mix(col, uLine, line * uLineAlpha * (1.0 - trail));
  col = mix(col, uAccent, line * uTrailLineAlpha * trail);
  col = mix(col, texture2D(tMountain, clamp(muv, 0.0, 1.0)).rgb, mountain);
  col = mix(col, uAccent, mountainEdge);
  // he stands on the rock: a soft contact shadow under his soles, there once the mountain is
  vec2 fd = (world - uFeet.xy) / uFeet.zw;
  col *= 1.0 - 0.55 * (1.0 - smoothstep(0.2, 1.0, length(fd))) * mountain * uWideIn;
  // with the helmet on, nothing of his head shows outside it: stray hairs above the chin line are hidden
  float hideHair = (1.0 - smoothstep(0.78, 0.84, huv.y)) * show * uHelmetMix * smoothstep(0.15, 1.0, uReveal);
  // studio light to dawn light: a touch darker and warmer once the mountain is around him
  vec3 graded = wide.rgb * mix(vec3(1.0), vec3(0.95, 0.92, 0.89), mountain);
  col = mix(col, graded, wideAlpha * (1.0 - hideHair));
  col = mix(col, face.rgb, faceAlpha * (1.0 - hideHair));
  col = mix(col, helmet.rgb, helmetAlpha * show);
  col = mix(col, uAccent, scan);
  gl_FragColor = vec4(col, 1.0);
  #include <colorspace_fragment>
}
`;

export interface HeroScene {
  /** The pinned scroll's position, 0..1. */
  setProgress(progress: number): void;
  /** Stop drawing (off screen or tab hidden). */
  pause(): void;
  resume(): void;
  dispose(): void;
}

const clamp01 = (v: number) => Math.max(0, Math.min(1, v));
const clamp = (v: number, lo: number, hi: number) => Math.max(lo, Math.min(hi, v));
const easeOut = (t: number) => 1 - Math.pow(1 - t, 3);
const easeInOut = (t: number) => (t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2);
const smooth = (range: number[], v: number) => {
  const k = clamp01((v - range[0]) / (range[1] - range[0]));
  return k * k * (3 - 2 * k);
};

/**
 * A smooth curve through keyframes that never overshoots (monotone cubic, Fritsch-Carlson): the camera keeps one
 * continuous speed through a keyframe instead of stopping there, and holds still where two keys are equal.
 */
function monotone(xs: number[], ys: number[]) {
  const n = xs.length;
  const dx = xs.slice(1).map((x, i) => x - xs[i]);
  const slope = ys.slice(1).map((y, i) => (y - ys[i]) / dx[i]);
  const tangent = ys.map((_, i) => {
    if (i === 0 || i === n - 1) return 0;
    if (slope[i - 1] * slope[i] <= 0) return 0;
    return (3 * (dx[i - 1] + dx[i])) / ((2 * dx[i] + dx[i - 1]) / slope[i - 1] + (dx[i] + 2 * dx[i - 1]) / slope[i]);
  });
  return (x: number) => {
    if (x <= xs[0]) return ys[0];
    if (x >= xs[n - 1]) return ys[n - 1];
    let i = 0;
    while (x > xs[i + 1]) i++;
    const h = dx[i];
    const s = (x - xs[i]) / h;
    const s2 = s * s;
    const s3 = s2 * s;
    return (
      (2 * s3 - 3 * s2 + 1) * ys[i] +
      (s3 - 2 * s2 + s) * h * tangent[i] +
      (-2 * s3 + 3 * s2) * ys[i + 1] +
      (s3 - s2) * h * tangent[i + 1]
    );
  };
}

function loadTexture(loader: TextureLoader, url: string) {
  return new Promise<Texture>((resolve, reject) => {
    loader.load(
      url,
      (texture) => {
        texture.colorSpace = SRGBColorSpace;
        texture.flipY = false; // the shader reads pictures top-down (y = 0 is the top row)
        texture.minFilter = LinearMipmapLinearFilter; // the camera pulls far back: mipmaps keep it from shimmering
        texture.magFilter = LinearFilter;
        texture.generateMipmaps = true;
        resolve(texture);
      },
      undefined,
      reject,
    );
  });
}

/**
 * Starts the campaign on `canvas`, sized to its parent. Resolves to null when WebGL or the pictures are unavailable,
 * so the caller keeps the still frame.
 */
export async function startHeroScene(canvas: HTMLCanvasElement, onFirstFrame: () => void): Promise<HeroScene | null> {
  let renderer: WebGLRenderer;
  try {
    renderer = new WebGLRenderer({ canvas, antialias: false, alpha: false, powerPreference: "high-performance" });
  } catch {
    return null;
  }
  const loader = new TextureLoader();
  let textures: Texture[];
  try {
    textures = await Promise.all(
      [CAMPAIGN_ASSETS.face, CAMPAIGN_ASSETS.wide, CAMPAIGN_ASSETS.helmet, CAMPAIGN_ASSETS.mountain].map(
        (url) => loadTexture(loader, url),
      ),
    );
  } catch {
    renderer.dispose();
    return null;
  }
  const [faceTexture, wideTexture, helmetTexture, mountainTexture] = textures;

  renderer.setClearColor(new Color(COLORS.field), 1);
  const camera = new OrthographicCamera(-1, 1, 1, -1, 0, 1);
  const quad = new PlaneGeometry(2, 2);

  // ---------- trail (ping-pong at a quarter of the screen's pixels: it is soft anyway)
  const trailTarget = () =>
    new WebGLRenderTarget(1, 1, { type: HalfFloatType, format: RGBAFormat, minFilter: LinearFilter, magFilter: LinearFilter, depthBuffer: false });
  let trailRead = trailTarget();
  let trailWrite = trailTarget();
  const trailMaterial = new ShaderMaterial({
    vertexShader: VERTEX,
    fragmentShader: TRAIL_FRAGMENT,
    uniforms: {
      tPrev: { value: null },
      uTexel: { value: new Vector2(1, 1) },
      uFrom: { value: new Vector2(-1, -1) },
      uTo: { value: new Vector2(-1, -1) },
      uAspect: { value: 1 },
      uRadius: { value: TRAIL.radius },
      uStrength: { value: 0 },
      uKeep: { value: 0.98 },
      uTime: { value: 0 },
      uDt: { value: 1 / 60 },
      uFlow: { value: TRAIL.flow },
      uSpread: { value: TRAIL.spread },
    },
  });
  const trailScene = new Scene();
  trailScene.add(new Mesh(quad, trailMaterial));
  const tu = trailMaterial.uniforms;

  // ---------- the campaign
  const material = new ShaderMaterial({
    vertexShader: VERTEX,
    fragmentShader: FRAGMENT,
    uniforms: {
      uTime: { value: 0 },
      uAspect: { value: 1 },
      uReveal: { value: 0 },
      uPace: { value: 0 },
      uMouse: { value: new Vector2(0.5, 0.5) },
      uLook: { value: new Vector2(0, 0) },
      uCam: { value: new Vector3(EYES.x, EYES.y, 300) },
      uV0: { value: 300 },
      uWorld: { value: new Vector2(WORLD.width, WORLD.height) },
      tTrail: { value: null },
      tFace: { value: faceTexture },
      tWide: { value: wideTexture },
      tHelmet: { value: helmetTexture },
      tMountain: { value: mountainTexture },
      uFaceRect: { value: FACE_RECT },
      uWideRect: { value: WIDE_RECT },
      uHelmetRect: { value: HELMET_ON_FACE },
      uEyes: { value: new Vector2(EYES.x, EYES.y) },
      uLineWidth: { value: LOOK.lineWidth },
      uLineAlpha: { value: LOOK.lineAlpha },
      uTrailLineAlpha: { value: LOOK.trailLineAlpha },
      uDetail: { value: LOOK.detail },
      uScale: { value: LOOK.scale },
      uSpeed: { value: LOOK.speed },
      uWarp: { value: LOOK.warp },
      uSlope: { value: LOOK.slope },
      uCursorIntensity: { value: LOOK.cursorIntensity },
      uCursorScale: { value: LOOK.cursorScale },
      uCursorBounce: { value: LOOK.cursorBounce },
      uRevealSize: { value: LOOK.revealSize },
      uParallax: { value: LOOK.parallax },
      uHelmetTilt: { value: LOOK.helmetTilt },
      uThreshold: { value: TRAIL.threshold },
      uSwap: { value: 0 },
      uSwapMoving: { value: 0 },
      uHelmetMix: { value: 1 },
      uWideIn: { value: 0 },
      uFaceKeep: { value: 1 },
      uMountainMix: { value: 0 },
      uFeet: { value: new Vector4(FIGURE.x, FIGURE.bottom - 1.5, 30, 5) },
      uGlowRadius: { value: LOOK.glowRadius },
      uGlowStrength: { value: LOOK.glowStrength },
      uField: { value: new Color(COLORS.field) },
      uGlow: { value: new Color(COLORS.glow) },
      uLine: { value: new Color(COLORS.line) },
      uAccent: { value: new Color(COLORS.accent) },
    },
  });
  const scene = new Scene();
  scene.add(new Mesh(quad, material));
  const u = material.uniforms;

  // ---------- the camera path, rebuilt for each screen shape: centre x, centre y, world pixels per screen height
  type Curve = (progress: number) => number;
  const still = (value: number): Curve => () => value;
  let path: { x: Curve; y: Curve; logV: Curve } = { x: still(EYES.x), y: still(EYES.y), logV: still(Math.log(300)) };
  const buildPath = (aspect: number) => {
    // scene 1: the portrait as tall as the hero, standing on the bottom edge. On a tall phone it is wider than the
    // screen (the shoulders run off the sides, so the face is big). Keep in step with .ad-hero-still img in hero.css.
    const faceHeight = Math.min(LOOK.faceHeight, (1.7 * aspect) / FACE_ASPECT);
    const v0 = FACE_RECT.w / faceHeight;
    const c0 = { x: FACE_RECT.x + FACE_RECT.z / 2, y: FACE_RECT.y + FACE_RECT.w - v0 / 2, v: v0 };
    // scene 2: the whole figure, crown to soles, filling 88 % of the height
    const v1 = (FIGURE.bottom - FIGURE.top) / 0.88;
    const c1 = { x: FIGURE.x, y: (FIGURE.top + FIGURE.bottom) / 2, v: v1 };
    // scene 4: the mountain photo covering the screen, kept on him as far as the photo allows
    const v2 = Math.min(WORLD.height, WORLD.usableWidth / aspect);
    const c2 = {
      x: clamp(FIGURE.x, (v2 * aspect) / 2, WORLD.usableWidth - (v2 * aspect) / 2),
      y: clamp((FIGURE.top + FIGURE.bottom) / 2, v2 / 2, WORLD.height - v2 / 2),
      v: v2,
    };
    const keys = [c0, c0, c1, c2, c2];
    path = {
      x: monotone(STAGE.camera, keys.map((c) => c.x)),
      y: monotone(STAGE.camera, keys.map((c) => c.y)),
      logV: monotone(STAGE.camera, keys.map((c) => Math.log(c.v))),
    };
    u.uV0.value = v0;
  };

  // ---------- size
  const resize = () => {
    const parent = canvas.parentElement;
    if (!parent) return;
    const { width, height } = parent.getBoundingClientRect();
    const ratio = Math.min(window.devicePixelRatio || 1, MAX_PIXEL_RATIO);
    renderer.setPixelRatio(ratio);
    renderer.setSize(width, height, false);
    const aspect = width / Math.max(1, height);
    u.uAspect.value = aspect;
    u.uLineWidth.value = LOOK.lineWidth * ratio;
    tu.uAspect.value = aspect;
    buildPath(aspect);
    const tw = Math.max(64, Math.round((width * ratio) / 4));
    const th = Math.max(64, Math.round((height * ratio) / 4));
    trailRead.setSize(tw, th);
    trailWrite.setSize(tw, th);
    (tu.uTexel.value as Vector2).set(1 / tw, 1 / th);
  };
  const sizeObserver = new ResizeObserver(resize);
  if (canvas.parentElement) sizeObserver.observe(canvas.parentElement);
  resize();

  /** The founder's face on screen (0..1, y up) and its width as a share of the screen width, through the camera. */
  const face = () => {
    const aspect = u.uAspect.value as number;
    const cam = u.uCam.value as Vector3;
    return {
      x: 0.5 + (EYES.x - cam.x) / (cam.z * aspect),
      y: 0.5 - (EYES.y - cam.y) / cam.z,
      width: EYES.headWidth / (cam.z * aspect),
    };
  };

  // ---------- pointer
  const pointer = { x: 0.5, y: 0.5, inside: false, lastMove: -Infinity };
  const onMove = (e: PointerEvent) => {
    const rect = canvas.getBoundingClientRect();
    pointer.x = (e.clientX - rect.left) / rect.width;
    pointer.y = 1 - (e.clientY - rect.top) / rect.height;
    pointer.inside = pointer.x >= 0 && pointer.x <= 1 && pointer.y >= 0 && pointer.y <= 1;
    pointer.lastMove = performance.now();
  };
  const onLeave = () => {
    pointer.inside = false;
  };
  window.addEventListener("pointermove", onMove, { passive: true });
  document.documentElement.addEventListener("pointerleave", onLeave);

  // ---------- loop
  let raf = 0;
  let running = false;
  let last = 0;
  let started = 0;
  let shown = false;
  let pace = 0;
  let progress = 0;
  const look = { x: 0, y: 0 };
  const eased = { x: 0.5, y: 0.5 };
  const brush = { x: -1, y: -1, pace: 0, idleClock: 0 };
  const swap = { clock: 0, progress: 1 };

  /** The idle cursor: a sweep across the face, alternating direction, then a pause (reference: 2.5 s legs). */
  const idlePosition = (clock: number) => {
    const cycle = IDLE.leg + IDLE.pause;
    const c = clock % cycle;
    if (c > IDLE.leg) return null;
    const k = easeInOut(c / IDLE.leg);
    const f = face();
    const dir = Math.floor(clock / cycle) % 2 === 0 ? 1 : -1;
    return { x: f.x + dir * (k - 0.5) * f.width * 1.5, y: f.y + 0.08 * Math.sin(k * Math.PI * 2) };
  };

  const frame = (now: number) => {
    raf = requestAnimationFrame(frame);
    if (!started) started = now;
    const dt = Math.min(0.05, last ? (now - last) / 1000 : 1 / 60);
    last = now;
    const elapsed = (now - started) / 1000;

    // ---- the scroll: camera and hand-overs
    const helmetMix = 1 - smooth(STAGE.helmetOut, progress);
    (u.uCam.value as Vector3).set(path.x(progress), path.y(progress), Math.exp(path.logV(progress)));
    u.uHelmetMix.value = helmetMix;
    u.uWideIn.value = smooth(STAGE.wideIn, progress);
    u.uFaceKeep.value = 1 - smooth(STAGE.faceOut, progress);
    u.uMountainMix.value = smooth(STAGE.mountain, progress);

    // ---- helmet on, helmet off: a clock that only runs while the hero is drawn
    swap.clock += dt;
    const leg = SWAP.change + SWAP.hold;
    const wearing = swap.clock < SWAP.first || Math.floor((swap.clock - SWAP.first) / leg) % 2 === 1;
    swap.progress = clamp01(swap.progress + ((wearing ? 1 : -1) * dt) / SWAP.change);
    u.uSwap.value = easeInOut(swap.progress);
    u.uSwapMoving.value = Math.sin(Math.PI * swap.progress);

    // ---- the brush: the real cursor while it moves, the idle cursor after the hand rests (scene 1 only)
    const resting = (now - pointer.lastMove) / 1000 > IDLE.after && elapsed > LOOK.revealSeconds && helmetMix > 0.5;
    let next: { x: number; y: number } | null = null;
    if (resting) {
      brush.idleClock += dt;
      next = idlePosition(brush.idleClock);
    } else {
      brush.idleClock = 0;
      if (pointer.inside) next = { x: pointer.x, y: pointer.y };
    }
    const aspect = u.uAspect.value as number;
    const from = tu.uFrom.value as Vector2;
    const to = tu.uTo.value as Vector2;
    if (next && brush.x >= 0) {
      const moved = Math.hypot((next.x - brush.x) * aspect, next.y - brush.y);
      brush.pace += (clamp01(moved / Math.max(dt, 1e-3) / 1.2) - brush.pace) * Math.min(1, dt * 8);
      from.set(brush.x, brush.y);
      to.set(next.x, next.y);
    } else {
      brush.pace = 0;
      if (next) {
        from.set(next.x, next.y);
        to.set(next.x, next.y);
      }
    }
    brush.x = next ? next.x : -1;
    brush.y = next ? next.y : -1;
    tu.uStrength.value = next ? Math.min(1, brush.pace * 1.6) : 0;
    tu.uRadius.value = TRAIL.radius * (0.75 + 0.5 * brush.pace);
    tu.uKeep.value = Math.pow(0.02, dt / TRAIL.fade);
    tu.uTime.value = now / 1000;
    tu.uDt.value = dt;
    tu.tPrev.value = trailRead.texture;
    renderer.setRenderTarget(trailWrite);
    renderer.render(trailScene, camera);
    renderer.setRenderTarget(null);
    [trailRead, trailWrite] = [trailWrite, trailRead];

    // ---- the field's cursor bump (eased position, swells with speed) and the look (portrait + helmet tilt)
    const target = next ?? { x: eased.x, y: eased.y };
    const follow = 1 - Math.exp(-dt * 3);
    eased.x += (target.x - eased.x) * follow;
    eased.y += (target.y - eased.y) * follow;
    pace += (brush.pace - pace) * Math.min(1, dt * 2);
    const looking = (pointer.inside || resting) && helmetMix > 0;
    const lookTarget = looking ? { x: (target.x - 0.5) * 2 * helmetMix, y: (target.y - 0.5) * 2 * helmetMix } : { x: 0, y: 0 };
    look.x += (lookTarget.x - look.x) * (1 - Math.exp(-dt * 2.5));
    look.y += (lookTarget.y - look.y) * (1 - Math.exp(-dt * 2.5));

    u.uTime.value = now / 1000;
    u.uReveal.value = easeOut(clamp01(elapsed / LOOK.revealSeconds));
    u.uPace.value = pace;
    (u.uMouse.value as Vector2).set(eased.x, eased.y);
    (u.uLook.value as Vector2).set(look.x, look.y);
    u.tTrail.value = trailRead.texture;
    renderer.render(scene, camera);
    if (!shown) {
      shown = true;
      onFirstFrame();
    }
  };

  const resume = () => {
    if (running) return;
    running = true;
    last = 0;
    raf = requestAnimationFrame(frame);
  };
  const pause = () => {
    running = false;
    cancelAnimationFrame(raf);
  };
  resume();

  return {
    setProgress(value) {
      progress = clamp01(value);
    },
    pause,
    resume,
    dispose() {
      pause();
      sizeObserver.disconnect();
      window.removeEventListener("pointermove", onMove);
      document.documentElement.removeEventListener("pointerleave", onLeave);
      trailRead.dispose();
      trailWrite.dispose();
      trailMaterial.dispose();
      material.dispose();
      textures.forEach((texture) => texture.dispose());
      quad.dispose();
      renderer.dispose();
    },
  };
}

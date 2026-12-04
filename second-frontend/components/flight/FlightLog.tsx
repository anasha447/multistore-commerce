/* eslint-disable @next/next/no-img-element */
"use client";

// Chapter two of the home page: the flight log. As the page scrolls, a paraglider comes down over a dark contour
// map in S-turns, swinging from one side of the screen to the other like a pilot setting up a landing, and draws
// an orange route behind it. At every turn there is one of the founder's seven photos. They all wait in their
// places in black and white; the one the glider has reached grows to one and a half times its size in its true
// colours. At the end the camera pulls back to the whole route, the quote lands and the signature is drawn.
//
// Without JavaScript, or with reduced motion, the same markup is a still gallery in colour with its captions.

import { useEffect, useRef } from "react";
import { acquireMotion } from "@/components/motion/smoothScroll";
import { FLIGHT_COPY, FLIGHT_STOPS } from "./flightLog.data";
import { createSignaturePen } from "./signaturePen";
import "./flight.css";

const N = FLIGHT_STOPS.length;
const GLIDER_SRC = "/flight/tracking-glider.webp";
/** the pilot in that picture, as shares of its width and height: the route point sits on him */
const PILOT = { x: 0.5, y: 0.886 };

// the scroll, in shares of the section: the flight, the pull-back to the whole route, then the landing
const FLIGHT_END = 0.82;
const OVERVIEW_END = 0.89;
const LANDING_IN = 0.92;

// the glider never stops: near a turn it slows to this share of its speed, over this share of the leg either side
const TURN_SLOW = 0.32;
const TURN_SPAN = 0.42;

interface Box { x: number; y: number; w: number; h: number }
type Pt = [number, number];
type Side = "left" | "right";

interface Layout {
  wide: boolean;
  unit: number;
  worldW: number;
  worldH: number;
  boxes: Box[];
  sides: Side[];
  start: Pt;
  turns: Pt[];
  end: Pt;
  /** where the camera keeps the glider, as a share of the stage's height */
  hold: number;
}

const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));
const lerp = (a: number, b: number, k: number) => a + (b - a) * k;
const smooth = (a: number, b: number, v: number) => {
  const k = clamp((v - a) / (b - a), 0, 1);
  return k * k * (3 - 2 * k);
};

function fit(i: number, maxW: number, maxH: number) {
  const s = FLIGHT_STOPS[i];
  const r = s.width / s.height;
  let w = maxW;
  let h = w / r;
  if (h > maxH) {
    h = maxH;
    w = h * r;
  }
  return { w, h };
}

/**
 * The route comes down the screen. Its turns alternate near the left and right edges, and each turn has its photo
 * just inside it, so the line sweeps across the screen between photos and runs down beside each one.
 */
function buildLayout(W: number, H: number): Layout {
  const wide = W >= 700;
  const u = wide ? H / 100 : W / 100;
  const hold = wide ? 0.47 : 0.42;
  const step = wide ? 76 * u : 96 * u;
  const edge = wide ? Math.max(0.07 * W, 40) : 7 * u; // the turn's distance from the screen edge
  const gap = wide ? Math.max(0.05 * W, 6 * u) : 7 * u; // between the turn and its photo
  const maxW = wide ? Math.min(34 * u, 0.25 * W) : 48 * u;
  const maxH = wide ? 36 * u : 54 * u;
  const y0 = Math.max(H * hold, wide ? 62 * u : 90 * u);
  const boxes: Box[] = [];
  const sides: Side[] = [];
  const turns: Pt[] = [];
  for (let i = 0; i < N; i++) {
    const side: Side = i % 2 === 0 ? "left" : "right";
    const { w, h } = fit(i, maxW, maxH);
    const cy = y0 + i * step;
    const tx = side === "left" ? edge : W - edge;
    const x = side === "left" ? tx + gap : tx - gap - w;
    boxes.push({ x, y: cy - h / 2, w, h });
    sides.push(side);
    turns.push([tx, cy]);
  }
  const start: Pt = [W * 0.62, y0 - (wide ? 58 : 80) * u];
  const end: Pt = [W * 0.5, turns[N - 1][1] + (wide ? 62 : 80) * u];
  return { wide, unit: u, worldW: W, worldH: end[1] + H * (1 - hold), boxes, sides, start, turns, end, hold };
}

/** Upright tangents at every turn (the glider's sideways speed is nil there), so each sweep is a clean S. */
function curves(l: Layout): string[] {
  const pts = [l.start, ...l.turns, l.end];
  const out: string[] = [];
  for (let i = 1; i < pts.length; i++) {
    const [ax, ay] = pts[i - 1];
    const [bx, by] = pts[i];
    const c = [ax, ay + (by - ay) * 0.55, bx, by - (by - ay) * 0.55];
    out.push(`C ${c.map((v) => v.toFixed(1)).join(" ")} ${bx.toFixed(1)} ${by.toFixed(1)}`);
  }
  return out;
}

/**
 * Scroll to distance along the route. The glider's speed dips smoothly near each turn (so the photo there has its
 * moment) but never reaches zero, so the scroll always moves something. Built as a table: for each distance, how
 * much scroll it takes to get there; then read backwards.
 */
function buildPace(turnAt: number[], total: number) {
  const samples = 600;
  const dist = new Float32Array(samples + 1);
  const time = new Float32Array(samples + 1);
  const legs = turnAt.map((d, i) => Math.max(1, d - (i ? turnAt[i - 1] : 0)));
  let acc = 0;
  for (let k = 0; k <= samples; k++) {
    const d = (k / samples) * total;
    let slow = 0;
    turnAt.forEach((ta, i) => {
      const w = legs[i] * TURN_SPAN;
      slow = Math.max(slow, Math.exp(-(((d - ta) / w) ** 2)));
    });
    const speed = 1 - (1 - TURN_SLOW) * slow;
    if (k) acc += total / samples / speed;
    dist[k] = d;
    time[k] = acc;
  }
  return (f: number) => {
    const target = clamp(f, 0, 1) * acc;
    let lo = 0;
    let hi = samples;
    while (hi - lo > 1) {
      const mid = (lo + hi) >> 1;
      if (time[mid] < target) lo = mid;
      else hi = mid;
    }
    const span = time[hi] - time[lo] || 1;
    return lerp(dist[lo], dist[hi], (target - time[lo]) / span);
  };
}

/** The photo that is "now": it lights up a little before the glider reaches its turn. */
function activeAt(at: number, turnAt: number[]): number {
  let a = -1;
  for (let i = 0; i < N; i++) {
    const prev = i ? turnAt[i - 1] : 0;
    if (at >= turnAt[i] - 0.4 * (turnAt[i] - prev)) a = i;
  }
  return a;
}

export function FlightLog() {
  const rootRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;

    const q = <T extends Element>(s: string) => root.querySelector<T>(s)!;
    const qa = <T extends Element>(s: string) => Array.from(root.querySelectorAll<T>(s));
    const stage = q<HTMLElement>(".fl-stage");
    const world = q<HTMLElement>(".fl-world");
    const svg = q<SVGSVGElement>(".fl-route");
    const ghost = q<SVGPathElement>(".fl-route-ghost");
    const line = q<SVGPathElement>(".fl-route-line");
    const marks = qa<SVGCircleElement>(".fl-wp");
    const stops = qa<HTMLElement>(".fl-stop");
    const caps = qa<HTMLElement>(".fl-cap");
    const glider = q<HTMLImageElement>(".fl-glider");
    const terrain = q<HTMLElement>(".fl-terrain");
    const intro = q<HTMLElement>(".fl-intro");
    const hud = q<HTMLElement>(".fl-hud");
    const hudWp = q<HTMLElement>(".fl-hud-wp");
    const hudDate = q<HTMLElement>(".fl-hud-date");
    const capsBox = q<HTMLElement>(".fl-caps");
    const landing = q<HTMLElement>(".fl-landing");
    const pen = createSignaturePen(q<HTMLCanvasElement>(".fl-signature-pen"));

    let layout: Layout | null = null;
    let total = 1;
    let turnAt: number[] = [];
    let pace = (f: number) => f;
    let shown = -2;
    let cancelled = false;
    let teardown = () => {};

    function measure() {
      const W = stage.clientWidth;
      const H = stage.clientHeight;
      const l = buildLayout(W, H);
      layout = l;
      world.style.width = `${l.worldW}px`;
      world.style.height = `${l.worldH}px`;
      svg.setAttribute("viewBox", `0 0 ${l.worldW} ${l.worldH}`);
      svg.setAttribute("width", String(l.worldW));
      svg.setAttribute("height", String(l.worldH));
      stops.forEach((el, i) => {
        const b = l.boxes[i];
        el.style.left = `${b.x}px`;
        el.style.top = `${b.y}px`;
        el.style.width = `${b.w}px`;
        el.style.height = `${b.h}px`;
        el.dataset.side = l.sides[i];
      });
      marks.forEach((m, i) => {
        m.setAttribute("cx", String(l.turns[i][0]));
        m.setAttribute("cy", String(l.turns[i][1]));
        m.setAttribute("r", String(Math.max(4, l.unit * (l.wide ? 0.8 : 1.4))));
      });
      // each turn's distance along the route: measure the route cut off at that turn
      const segs = curves(l);
      const move = `M ${l.start[0].toFixed(1)} ${l.start[1].toFixed(1)}`;
      turnAt = l.turns.map((_, i) => {
        ghost.setAttribute("d", `${move} ${segs.slice(0, i + 1).join(" ")}`);
        return ghost.getTotalLength();
      });
      const d = `${move} ${segs.join(" ")}`;
      ghost.setAttribute("d", d);
      line.setAttribute("d", d);
      total = line.getTotalLength();
      line.style.strokeDasharray = `${total} ${total}`;
      pace = buildPace(turnAt, total);
      glider.style.width = `${Math.round(l.wide ? clamp(l.unit * 7.5, 54, 96) : l.unit * 15)}px`;
      shown = -2;
    }

    function render(p: number) {
      const l = layout;
      if (!l) return;
      const W = stage.clientWidth;
      const H = stage.clientHeight;
      const at = pace(p / FLIGHT_END);
      line.style.strokeDashoffset = String(total - at);

      // the glider rides the tip, banking into the sweep (towards the side it is heading)
      const tip = ghost.getPointAtLength(at);
      const a = ghost.getPointAtLength(Math.max(0, at - 3));
      const b = ghost.getPointAtLength(Math.min(total, at + 3));
      const len = Math.hypot(b.x - a.x, b.y - a.y) || 1;
      const bank = clamp(((b.x - a.x) / len) * 24, -20, 20);
      glider.style.transform = `translate(${tip.x}px, ${tip.y}px) translate(-${PILOT.x * 100}%, -${PILOT.y * 100}%) rotate(${bank.toFixed(2)}deg)`;

      // the camera comes down with the glider, then pulls back to the whole route
      const camY = clamp(tip.y - l.hold * H, 0, Math.max(0, l.worldH - H));
      // the brand's ridge lines, far below: they drift at half the camera's pace
      terrain.style.backgroundPositionY = `${(-camY * 0.5).toFixed(1)}px`;
      const over = smooth(FLIGHT_END, OVERVIEW_END, p);
      const so = Math.min(W / l.worldW, H / l.worldH) * 0.92;
      const s = lerp(1, so, over);
      const tx = lerp(0, (W - l.worldW * so) / 2, over);
      const ty = lerp(-camY, (H - l.worldH * so) / 2, over);
      world.style.transform = `translate3d(${tx.toFixed(1)}px, ${ty.toFixed(1)}px, 0) scale(${s.toFixed(4)})`;

      // which photo is big and in colour; its words go on the other side of the screen
      const now = activeAt(at, turnAt);
      if (now !== shown) {
        shown = now;
        stops.forEach((el, i) => {
          el.classList.toggle("is-active", i === now);
          el.classList.toggle("is-seen", i < now);
        });
        caps.forEach((el, i) => el.classList.toggle("is-active", i === now));
        capsBox.dataset.side = now >= 0 && l.sides[now] === "left" ? "right" : "left";
        marks.forEach((m, i) => m.classList.toggle("is-seen", i <= now));
        hudWp.textContent = `WP ${String(Math.max(now + 1, 0)).padStart(2, "0")} / ${String(N).padStart(2, "0")}`;
        hudDate.textContent = now >= 0 ? FLIGHT_STOPS[now].date : "Take-off";
      }

      // the title card lifts away as the flight begins
      const introK = smooth(0, 0.03, p);
      intro.style.opacity = String(1 - introK);
      intro.style.transform = `translateY(${(-introK * 6).toFixed(2)}vh)`;
      intro.style.visibility = introK >= 1 ? "hidden" : "visible";

      // the landing: the instruments fade, the route dims, the quote arrives, then the pen signs
      hud.style.opacity = String(1 - over);
      capsBox.style.opacity = String(1 - over);
      const land = smooth(OVERVIEW_END + 0.005, LANDING_IN, p);
      landing.style.opacity = String(land);
      landing.style.visibility = land > 0.001 ? "visible" : "hidden";
      landing.style.setProperty("--fl-land", String(land));
      if (p >= LANDING_IN + 0.01) pen.play();
      else if (p < OVERVIEW_END) pen.reset();
    }

    (async () => {
      const { motion, release } = await acquireMotion();
      if (cancelled) {
        release();
        return;
      }
      const { gsap, ScrollTrigger } = motion;
      root.classList.add("is-live");
      // the map moves faster than lazy loading looks ahead: fetch all seven now that the flight is on
      root.querySelectorAll("img").forEach((img) => (img.loading = "eager"));
      measure();
      const proxy = { p: 0 };
      const offset = parseFloat(getComputedStyle(stage).top) || 0;
      const tween = gsap.to(proxy, {
        p: 1,
        ease: "none",
        onUpdate: () => render(proxy.p),
        scrollTrigger: {
          trigger: root,
          start: `top top+=${offset}`,
          end: "bottom bottom",
          scrub: 1,
          invalidateOnRefresh: true,
          onRefresh: () => {
            measure();
            render(proxy.p);
          },
        },
      });
      render(0);
      ScrollTrigger.refresh();
      teardown = () => {
        tween.scrollTrigger?.kill();
        tween.kill();
        release();
      };
    })();

    return () => {
      cancelled = true;
      teardown();
      pen.destroy();
      root.classList.remove("is-live");
    };
  }, []);

  const [lead, rest] = FLIGHT_COPY.headline;

  return (
    <section ref={rootRef} className="fl" aria-labelledby="fl-title">
      <div className="fl-stage">
        <div className="fl-terrain" aria-hidden="true" />
        <div className="fl-world">
          <svg className="fl-route" aria-hidden="true">
            <path className="fl-route-ghost" />
            <path className="fl-route-line" />
            {FLIGHT_STOPS.map((s) => (
              <circle key={s.src} className="fl-wp" />
            ))}
          </svg>
          <ol className="fl-stops">
            {FLIGHT_STOPS.map((s, i) => (
              <li key={s.src} className="fl-stop">
                <figure>
                  <div className="fl-frame">
                    <img src={s.src} width={s.width} height={s.height} alt={s.alt} loading="lazy" decoding="async" />
                    {s.stamp && <span className="fl-stamp">{s.stamp}</span>}
                  </div>
                  <figcaption className="fl-figcap">
                    <span className="fl-figcap-meta">
                      WP {String(i + 1).padStart(2, "0")} · {s.date}
                    </span>
                    <strong>{s.title}</strong>
                    <span>{s.line}</span>
                  </figcaption>
                </figure>
              </li>
            ))}
          </ol>
          <img className="fl-glider" src={GLIDER_SRC} alt="" aria-hidden="true" />
        </div>

        <div className="fl-intro">
          <p className="fl-eyebrow">{FLIGHT_COPY.eyebrow}</p>
          <h2 id="fl-title" className="fl-title">
            <span>{lead}</span>
            <span>
              {rest.replace("climb.", "")}
              <em>climb.</em>
            </span>
          </h2>
          <p className="fl-lede">{FLIGHT_COPY.intro}</p>
          <span className="fl-cue" aria-hidden="true">Scroll to fly</span>
        </div>

        <div className="fl-hud" aria-hidden="true">
          <span className="fl-hud-label">Flight log</span>
          <span className="fl-hud-wp">WP 00 / 07</span>
          <span className="fl-hud-date">Take-off</span>
        </div>

        <div className="fl-caps" aria-hidden="true">
          {FLIGHT_STOPS.map((s, i) => (
            <div key={s.src} className="fl-cap">
              <span className="fl-cap-meta">
                {String(i + 1).padStart(2, "0")} — {s.date}
              </span>
              <strong className="fl-cap-title">{s.title}</strong>
              <span className="fl-cap-line">{s.line}</span>
            </div>
          ))}
        </div>

        <div className="fl-landing">
          <blockquote className="fl-quote">“{FLIGHT_COPY.quote}”</blockquote>
          <div className="fl-signature">
            <img
              className="fl-signature-still"
              src="/flight/signature.png"
              width={888}
              height={393}
              alt={FLIGHT_COPY.signatureLabel}
              loading="lazy"
              decoding="async"
            />
            <canvas className="fl-signature-pen" width={888} height={393} aria-hidden="true" />
          </div>
          <span className="fl-sign-role">Founder, Adventure Dose</span>
        </div>
      </div>
    </section>
  );
}

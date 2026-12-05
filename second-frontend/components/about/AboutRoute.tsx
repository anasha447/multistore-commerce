/* eslint-disable @next/next/no-img-element */
"use client";

// The About page's short flight: the same language as the home page's Flight log, on paper instead of the field.
// An orange route is drawn down the page as it scrolls, passing beside each photo. The photos wait in black and
// white; the one the route has reached grows a little and shows its true colours. The last stop is the certificate,
// and its stamp lands when it is reached.
//
// Without JavaScript, or with reduced motion, it is a still column of colour photos with the route fully drawn.

import { useEffect, useRef } from "react";

export interface AboutStop {
  src: string;
  width: number;
  height: number;
  title: string;
  line: string;
  alt: string;
  stamp?: string;
}

const clamp = (v: number, lo: number, hi: number) =>
  Math.min(hi, Math.max(lo, v));

export function AboutRoute({ stops }: { stops: AboutStop[] }) {
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;

    const svg = root.querySelector<SVGSVGElement>(".ab-route")!;
    const line = root.querySelector<SVGPathElement>(".ab-route-line")!;
    const frames = Array.from(root.querySelectorAll<HTMLElement>(".ab-frame"));
    const items = Array.from(root.querySelectorAll<HTMLElement>(".ab-stop"));
    let total = 1;
    let turns: number[] = [];
    let frame = 0;
    let shown = -2;

    // the route: from the top centre, an S to the inner edge of each photo, ending under the last one
    function measure() {
      const box = root!.getBoundingClientRect();
      const W = box.width;
      const H = box.height;
      svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
      const pts: [number, number][] = [[W / 2, 0]];
      frames.forEach((f) => {
        const r = f.getBoundingClientRect();
        const cx = r.left - box.left + r.width / 2;
        const onLeft = cx < W / 2;
        const x = onLeft
          ? r.right - box.left + Math.min(28, W * 0.04)
          : r.left - box.left - Math.min(28, W * 0.04);
        pts.push([clamp(x, 8, W - 8), r.top - box.top + r.height / 2]);
      });
      pts.push([W / 2, H]);
      let d = `M ${pts[0][0].toFixed(1)} ${pts[0][1].toFixed(1)}`;
      turns = [];
      for (let i = 1; i < pts.length; i++) {
        const [ax, ay] = pts[i - 1];
        const [bx, by] = pts[i];
        const k = (by - ay) * 0.55;
        d += ` C ${ax.toFixed(1)} ${(ay + k).toFixed(1)} ${bx.toFixed(1)} ${(by - k).toFixed(1)} ${bx.toFixed(1)} ${by.toFixed(1)}`;
        if (i < pts.length - 1) turns.push(by / H);
      }
      line.setAttribute("d", d);
      total = line.getTotalLength();
      line.style.strokeDasharray = `${total} ${total}`;
      shown = -2;
      render();
    }

    // how far the route is drawn: down to a line a little above the middle of the screen
    function render() {
      frame = 0;
      const box = root!.getBoundingClientRect();
      const reach = window.innerHeight * 0.58 - box.top;
      const p = clamp(reach / box.height, 0, 1);
      line.style.strokeDashoffset = String(total * (1 - p));
      let now = -1;
      turns.forEach((t, i) => {
        if (p >= t - 0.06) now = i;
      });
      if (now !== shown) {
        shown = now;
        items.forEach((el, i) => {
          el.classList.toggle("is-active", i === now);
          el.classList.toggle("is-seen", i < now);
        });
      }
    }

    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(render);
    };
    root.classList.add("is-live");
    const ro = new ResizeObserver(measure);
    ro.observe(root);
    // a photo that finishes loading changes the column's height
    frames.forEach((f) =>
      f.querySelector("img")?.addEventListener("load", measure, { once: true }),
    );
    window.addEventListener("scroll", onScroll, { passive: true });
    measure();

    return () => {
      ro.disconnect();
      window.removeEventListener("scroll", onScroll);
      if (frame) cancelAnimationFrame(frame);
      root.classList.remove("is-live");
    };
  }, []);

  return (
    <div ref={rootRef} className="ab-stops">
      <svg className="ab-route" aria-hidden="true" preserveAspectRatio="none">
        <path className="ab-route-line" />
      </svg>
      <ol className="ab-list">
        {stops.map((s, i) => (
          <li key={s.src} className="ab-stop">
            <figure>
              <div className="ab-frame">
                <img
                  src={s.src}
                  width={s.width}
                  height={s.height}
                  alt={s.alt}
                  loading="lazy"
                  decoding="async"
                />
                {s.stamp && <span className="ab-stamp">{s.stamp}</span>}
              </div>
              <figcaption className="ab-cap">
                <span className="ab-cap-meta">
                  {String(i + 1).padStart(2, "0")}
                </span>
                <strong>{s.title}</strong>
                <span>{s.line}</span>
              </figcaption>
            </figure>
          </li>
        ))}
      </ol>
    </div>
  );
}

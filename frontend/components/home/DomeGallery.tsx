"use client";

// "Who Drinks Mate?" — faithful port of Matessa Landing v4 §Who Drinks Mate.
// Staggered-column photo sphere (35 segments, 5 rows offset per column) viewed from
// inside; a drag turns it and lets it glide, and the page scrolls past it (domeMotion.ts);
// a tap (not a drag) opens the photo in colour. Radius is responsive via ResizeObserver.

import { useEffect, useRef, useState } from "react";
import { domeMotion } from "@/components/home/domeMotion";

const IMAGES = [
  "/brand/gal-messi2.webp",
  "/brand/gal-yani.webp",
  "/brand/gal-43.webp",
  "/brand/gal-inch.webp",
  "/brand/gal-suarez.webp",
  "/brand/gal-nymar.webp",
  "/brand/gal-maradona.webp",
  "/brand/gal-review2.webp",
  "/brand/gal-chivara.webp",
  "/brand/gal-alex.webp",
  "/brand/gal-review3.webp",
];

const SEG = 35;
const UNIT = 360 / SEG / 2;
const EVEN_YS = [-4, -2, 0, 2, 4];
const ODD_YS = [-3, -1, 1, 3, 5];

/** The small photo on the dome: already grey, so the browser has no filter to run on 175 moving tiles. */
const tileOf = (src: string) => src.replace(".webp", "-tile.webp");

export function DomeGallery() {
  const [mounted, setMounted] = useState(false);
  const [zoom, setZoom] = useState<string | null>(null);
  const rootRef = useRef<HTMLDivElement>(null);
  const sphereRef = useRef<HTMLDivElement>(null);
  const moved = useRef(false);

  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => setMounted(true), []);

  useEffect(() => {
    if (!mounted) return;
    const root = rootRef.current;
    const sphere = sphereRef.current;
    if (!root || !sphere) return;

    // Responsive radius, exactly like the design.
    const ro = new ResizeObserver((entries) => {
      const cr = entries[0].contentRect;
      const w = Math.max(1, cr.width);
      const h = Math.max(1, cr.height);
      const basis = w / h >= 1.3 ? w : Math.min(w, h);
      let radius = Math.min(basis * 0.5, h * 1.35);
      radius = Math.max(w < 768 ? 620 : 900, Math.min(radius, 1400));
      root.style.setProperty("--radius", `${Math.round(radius)}px`);
    });
    ro.observe(root);

    const stage = root.querySelector<HTMLElement>(".mtsa-stage");
    const stop = stage ? domeMotion(stage, sphere, moved) : undefined;
    return () => {
      stop?.();
      ro.disconnect();
    };
  }, [mounted]);

  // Tiles: columns x = -37 + c*2, rows staggered per column parity.
  const tiles: { yaw: number; pitch: number; src: string }[] = [];
  let k = 0;
  for (let c = 0; c < SEG; c++) {
    const x = -37 + c * 2;
    const ys = c % 2 === 0 ? EVEN_YS : ODD_YS;
    for (const y of ys) {
      tiles.push({ yaw: UNIT * (x + 0.5), pitch: UNIT * (y - 0.5), src: IMAGES[k % IMAGES.length] });
      k++;
    }
  }

  return (
    <section id="gallery" style={{ background: "#F9F7F3" }}>
      <h2
        className="font-heading"
        style={{
          margin: 0,
          padding: "clamp(56px, 7vw, 116px) 20px clamp(26px, 4vw, 44px)",
          fontWeight: 700,
          fontSize: "clamp(32px, 3.8vw, 50px)",
          letterSpacing: "-0.01em",
          color: "#2F3B28",
          textAlign: "center",
        }}
      >
        Who Drinks Mate?
      </h2>
      <div style={{ position: "relative", overflow: "hidden", background: "#4A4133" }}>
        <div
          aria-hidden="true"
          style={{
            position: "absolute",
            inset: 0,
            backgroundImage: "url('/brand/bgdemo.webp')",
            backgroundSize: "cover",
            backgroundPosition: "center",
            filter: "grayscale(1) brightness(0.92)",
          }}
        />
        {/* soft cream curve at the top — the dark gallery arches UP into the white space
            (convex: thin cream in the middle, thicker at the edges). */}
        <svg
          aria-hidden="true"
          viewBox="0 0 1440 120"
          preserveAspectRatio="none"
          style={{ position: "absolute", top: -1, left: 0, width: "100%", height: "clamp(48px, 6vw, 100px)", zIndex: 5, display: "block" }}
        >
          <path d="M0,0 L1440,0 L1440,96 C1080,12 360,12 0,96 Z" fill="#F9F7F3" />
        </svg>
        <div
          ref={rootRef}
          className={`mtsa-dome${zoom ? " mtsa-dome-open" : ""}`}
          // Width-based so the dome is compact on phones and grows on desktop.
          // (svh made it ~750px on a tall phone but only ~735px on a laptop.)
          style={{ position: "relative", height: "clamp(560px, 60vw, 980px)" }}
        >
          <div
            style={{
              position: "absolute",
              bottom: "calc(9vw + 14px)",
              left: 0,
              right: 0,
              zIndex: 10,
              fontFamily: "var(--font-body)",
              fontSize: 12,
              fontWeight: 700,
              letterSpacing: "0.18em",
              textTransform: "uppercase",
              color: "rgba(249,247,243,0.75)",
              textAlign: "center",
              pointerEvents: "none",
            }}
          >
            Drag to Explore · Tap a Photo
          </div>
          <div className="mtsa-stage" role="group" aria-label="Draggable photo dome of mate drinkers">
            <div className="mtsa-sphere" ref={sphereRef}>
              {mounted &&
                tiles.map((t, i) => (
                  <div
                    key={i}
                    className="mtsa-sphere-item"
                    style={{ transform: `rotateY(${t.yaw}deg) rotateX(${t.pitch}deg) translateZ(var(--radius))` }}
                  >
                    <div
                      className="mtsa-tile"
                      onClick={() => {
                        if (!moved.current) setZoom(t.src);
                      }}
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img src={tileOf(t.src)} alt="Mate drinker" draggable={false} loading="lazy" decoding="async" />
                    </div>
                  </div>
                ))}
            </div>
          </div>
          <div className="mtsa-dome-overlay" onClick={() => setZoom(null)} role="dialog" aria-label="Photo">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            {zoom && <img src={zoom} alt="Mate drinker enlarged" />}
          </div>
        </div>
      </div>
    </section>
  );
}

"use client";

// Motion for the About page, laid over a page that is already complete without it. Each part marked `data-reveal`
// comes in once as it reaches the screen: text rises a little and fades in, a photo opens from the bottom while it
// settles from a slight zoom. The full-width photo of the last chapter drifts slower than the page (parallax).
//
// Without JavaScript, or with reduced motion, everything is simply shown.

import { useEffect, useRef, type ReactNode } from "react";

export function AboutReveal({ children }: { children: ReactNode }) {
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const root = rootRef.current;
    if (!root || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;

    const parts = Array.from(root.querySelectorAll<HTMLElement>("[data-reveal]"));
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((e) => {
          if (!e.isIntersecting) return;
          e.target.classList.add("is-in");
          io.unobserve(e.target);
        });
      },
      { rootMargin: "0px 0px -12% 0px" },
    );
    parts.forEach((p) => io.observe(p));
    root.classList.add("is-live");

    // the drop band's photo: moves at a fraction of the scroll while the band is on screen
    const bands = Array.from(root.querySelectorAll<HTMLElement>(".ab-drop"));
    let frame = 0;
    const render = () => {
      frame = 0;
      const vh = window.innerHeight;
      bands.forEach((b) => {
        const r = b.getBoundingClientRect();
        if (r.bottom < 0 || r.top > vh) return;
        // -1 as the band enters at the bottom, 1 as it leaves at the top
        const t = (vh - r.top) / (vh + r.height) * 2 - 1;
        b.style.setProperty("--ab-par", t.toFixed(3));
      });
    };
    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(render);
    };
    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll);
    render();

    return () => {
      io.disconnect();
      window.removeEventListener("scroll", onScroll);
      window.removeEventListener("resize", onScroll);
      if (frame) cancelAnimationFrame(frame);
      root.classList.remove("is-live");
    };
  }, []);

  return (
    <div ref={rootRef} className="ab-reveal">
      {children}
    </div>
  );
}

"use client";

// Charts draw themselves the first time they come into view: lines trace, rings sweep, bars grow.
// Only `.anim` elements, only once, and not at all with reduced motion (the CSS keeps them still).
// (ADR-0016, eighth amendment)
import { useEffect } from "react";

export function RevealCharts() {
  useEffect(() => {
    const els = [...document.querySelectorAll<HTMLElement>(".admin .anim")];
    if (!("IntersectionObserver" in window)) {
      els.forEach((el) => el.classList.add("is-in"));
      return;
    }
    const io = new IntersectionObserver(
      (entries) =>
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-in");
            io.unobserve(entry.target);
          }
        }),
      { threshold: 0.25 },
    );
    els.forEach((el) => io.observe(el));
    return () => io.disconnect();
  }, []);
  return null;
}

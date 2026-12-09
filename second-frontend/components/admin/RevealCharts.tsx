"use client";

// Charts draw themselves the first time they come into view: lines trace, rings sweep, bars grow.
// Only `.anim` elements, only once, and not at all with reduced motion (the CSS keeps them still).
// Mounted once in the admin shell, so it also serves charts that arrive later: another page opened
// from the sidebar, a tab switched, a list filtered. Without that, a chart outside the dashboard
// would stay hidden. (ADR-0016, eighth amendment)
import { useEffect } from "react";

const SELECTOR = ".admin .anim:not(.is-in)";

export function RevealCharts() {
  useEffect(() => {
    if (!("IntersectionObserver" in window)) {
      const showAll = () => document.querySelectorAll(SELECTOR).forEach((el) => el.classList.add("is-in"));
      showAll();
      const mo = new MutationObserver(showAll);
      mo.observe(document.body, { childList: true, subtree: true });
      return () => mo.disconnect();
    }

    const watched = new WeakSet<Element>();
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
    const watchNew = () =>
      document.querySelectorAll(SELECTOR).forEach((el) => {
        if (watched.has(el)) return;
        watched.add(el);
        io.observe(el);
      });

    watchNew();
    const mo = new MutationObserver(watchNew);
    mo.observe(document.body, { childList: true, subtree: true });
    return () => {
      mo.disconnect();
      io.disconnect();
    };
  }, []);
  return null;
}

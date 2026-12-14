"use client";

import { useEffect } from "react";

// The page is drawn twice (phone and desktop copies, one hidden), so a plain #id could point at the hidden copy.
// This scrolls to the visible section named by the address's #part, on arrival and when a jump link is used.
export function SectionJump() {
  useEffect(() => {
    const go = (smooth: boolean) => {
      const name = decodeURIComponent(location.hash.slice(1));
      if (!/^[a-z-]+$/.test(name)) return;
      const target = [...document.querySelectorAll<HTMLElement>(`[data-section="${name}"]`)].find((el) => el.offsetParent !== null);
      const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      target?.scrollIntoView({ behavior: smooth && !reduce ? "smooth" : "auto", block: "start" });
    };
    go(false);
    const onHash = () => go(true);
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);
  return null;
}

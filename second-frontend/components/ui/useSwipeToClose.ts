"use client";

// Swipe a panel that came from the left back out to close it. The panel follows the finger; let go past a third of
// its width, or with a quick flick, and it closes, otherwise it springs back. The swipe may start anywhere in `area`
// (the panel or the dimmed page beside it). A mostly vertical move is left alone, so the panel's list still scrolls.
import { useEffect, type RefObject } from "react";

export function useSwipeToClose(
  area: RefObject<HTMLElement | null>,
  panel: RefObject<HTMLElement | null>,
  open: boolean,
  onClose: () => void,
) {
  useEffect(() => {
    const touched = area.current;
    const moving = panel.current;
    if (!open || !touched || !moving) return;
    let startX = 0;
    let startY = 0;
    let startAt = 0;
    let moved = 0;
    let axis: "x" | "y" | null = null;
    let tracking = false;

    const release = () => {
      moving.style.transition = "";
      moving.style.transform = "";
    };

    const onStart = (e: TouchEvent) => {
      if (e.touches.length !== 1) return;
      tracking = true;
      axis = null;
      moved = 0;
      startX = e.touches[0].clientX;
      startY = e.touches[0].clientY;
      startAt = performance.now();
    };

    const onMove = (e: TouchEvent) => {
      if (!tracking) return;
      const x = e.touches[0].clientX - startX;
      const y = e.touches[0].clientY - startY;
      if (!axis) {
        if (Math.abs(x) < 8 && Math.abs(y) < 8) return;
        axis = Math.abs(x) > Math.abs(y) ? "x" : "y";
        if (axis === "y") {
          tracking = false;
          return;
        }
        moving.style.transition = "none";
      }
      moved = Math.max(0, -x); // only toward closing; pulling it further open does nothing
      moving.style.transform = `translateX(${-moved}px)`;
      e.preventDefault();
    };

    const onEnd = () => {
      if (!tracking) return;
      tracking = false;
      if (axis !== "x") return;
      const speed = moved / Math.max(1, performance.now() - startAt); // px per ms
      release();
      if (moved > moving.offsetWidth / 3 || (moved > 30 && speed > 0.5)) onClose();
    };

    touched.addEventListener("touchstart", onStart, { passive: true });
    touched.addEventListener("touchmove", onMove, { passive: false });
    touched.addEventListener("touchend", onEnd);
    touched.addEventListener("touchcancel", onEnd);
    return () => {
      touched.removeEventListener("touchstart", onStart);
      touched.removeEventListener("touchmove", onMove);
      touched.removeEventListener("touchend", onEnd);
      touched.removeEventListener("touchcancel", onEnd);
      release();
    };
  }, [area, panel, open, onClose]);
}

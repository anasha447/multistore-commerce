"use client";

// Swipe a side panel back the way it came to close it, as on a phone's own menus. The panel follows the finger;
// let go past a third of its width, or with a quick flick, and it closes, otherwise it springs back. A mostly
// vertical move is left alone, so the panel's own list still scrolls.
import { useEffect, type RefObject } from "react";

export function useSwipeToClose(
  ref: RefObject<HTMLElement | null>,
  side: "left" | "right",
  open: boolean,
  onClose: () => void,
) {
  useEffect(() => {
    const panel = ref.current;
    if (!panel || !open) return;
    const closing = side === "left" ? -1 : 1; // the direction that closes the panel
    let startX = 0;
    let startY = 0;
    let startAt = 0;
    let moved = 0;
    let axis: "x" | "y" | null = null;
    let tracking = false;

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
        panel.style.transition = "none";
      }
      moved = Math.max(0, closing * x); // only toward closing; pulling it further open does nothing
      panel.style.transform = `translateX(${closing * moved}px)`;
      e.preventDefault();
    };

    const onEnd = () => {
      if (!tracking) return;
      tracking = false;
      if (axis !== "x") return;
      const speed = moved / Math.max(1, performance.now() - startAt); // px per ms
      panel.style.transition = "";
      panel.style.transform = "";
      // React removes the open class before the next paint, so the panel slides on from where the finger left it
      if (moved > panel.offsetWidth / 3 || (moved > 30 && speed > 0.5)) onClose();
    };

    panel.addEventListener("touchstart", onStart, { passive: true });
    panel.addEventListener("touchmove", onMove, { passive: false });
    panel.addEventListener("touchend", onEnd);
    panel.addEventListener("touchcancel", onEnd);
    return () => {
      panel.removeEventListener("touchstart", onStart);
      panel.removeEventListener("touchmove", onMove);
      panel.removeEventListener("touchend", onEnd);
      panel.removeEventListener("touchcancel", onEnd);
      panel.style.transition = "";
      panel.style.transform = "";
    };
  }, [ref, side, open, onClose]);
}

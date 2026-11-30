"use client";

// A number that counts up to its value once, when the page opens. Shown at once with reduced motion.
// (ADR-0016, eighth amendment)
import { useEffect, useState } from "react";
import { formatMoney } from "@/lib/utils/money";

export function CountUp({ value, money, duration = 1100 }: { value: number; money?: boolean; duration?: number }) {
  const [shown, setShown] = useState(value);

  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches || value === 0) return;
    let raf = 0;
    const start = performance.now();
    const step = (now: number) => {
      // a frame's timestamp can be a little before `start`: never let progress go below 0
      const t = Math.min(1, Math.max(0, (now - start) / duration));
      setShown(value * (1 - Math.pow(1 - t, 3)));
      if (t < 1) raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  }, [value, duration]);

  const rounded = Math.round(shown);
  return <>{money ? formatMoney(rounded) : rounded.toLocaleString("en-IN")}</>;
}

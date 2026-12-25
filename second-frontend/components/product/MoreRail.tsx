"use client";

// More from the category, in one row that scrolls left and right: a swipe on a phone (the next tile looks in from the
// edge), the wheel, the keyboard or the two arrows on a computer. The arrows show only when there is more than fits.
import { useEffect, useRef, useState } from "react";
import type { GearTileData } from "@/lib/server/catalog";
import { GearTile } from "@/components/gear/GearTile";

export function MoreRail({ tiles, label }: { tiles: GearTileData[]; label: string }) {
  const railRef = useRef<HTMLUListElement>(null);
  const [ends, setEnds] = useState({ start: true, end: true });

  useEffect(() => {
    const rail = railRef.current;
    if (!rail) return;
    const read = () => {
      const start = rail.scrollLeft <= 2;
      const end = rail.scrollLeft + rail.clientWidth >= rail.scrollWidth - 2;
      setEnds((was) => (was.start === start && was.end === end ? was : { start, end }));
    };
    const resized = new ResizeObserver(read); // also reports the first size, and a layout that becomes visible
    resized.observe(rail);
    rail.addEventListener("scroll", read, { passive: true });
    return () => {
      resized.disconnect();
      rail.removeEventListener("scroll", read);
    };
  }, []);

  const move = (direction: 1 | -1) => {
    const rail = railRef.current;
    if (!rail) return;
    const calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    rail.scrollBy({ left: direction * rail.clientWidth * 0.8, behavior: calm ? "auto" : "smooth" });
  };

  return (
    <div className="gt-rail-wrap">
      <ul className="gt-rail" ref={railRef} aria-label={label}>
        {tiles.map((t, i) => (
          <GearTile key={t.id} tile={t} index={i} />
        ))}
      </ul>
      {!(ends.start && ends.end) && (
        <div className="gt-rail-nav">
          <button type="button" onClick={() => move(-1)} disabled={ends.start} aria-label="Previous products">
            <span aria-hidden="true">←</span>
          </button>
          <button type="button" onClick={() => move(1)} disabled={ends.end} aria-label="Next products">
            <span aria-hidden="true">→</span>
          </button>
        </div>
      )}
    </div>
  );
}

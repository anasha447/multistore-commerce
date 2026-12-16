"use client";

// A row of slides that the browser itself swipes and snaps (CSS scroll snap): which slide is in view, and how to
// go to one. Put `ref`, `onScroll` and SWIPE_TRACK on the row; each direct child is one slide.
import { useRef, useState } from "react";

export const SWIPE_TRACK =
  "relative flex snap-x snap-mandatory overflow-x-auto overflow-y-hidden overscroll-x-contain [scrollbar-width:none] [&::-webkit-scrollbar]:hidden";
export const SWIPE_SLIDE = "w-full shrink-0 snap-center snap-always";

export function useSwipeTrack() {
  const ref = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState(0);
  // where an arrow is moving to, so a quick second tap counts from there and not from the slide still in view
  const aim = useRef({ slide: 0, until: 0 });

  const onScroll = () => {
    const track = ref.current;
    if (!track) return;
    const slides = Array.from(track.children) as HTMLElement[];
    const middle = track.scrollLeft + track.clientWidth / 2;
    const at = slides.findIndex((s) => middle < s.offsetLeft + s.offsetWidth);
    setActive(at === -1 ? slides.length - 1 : at);
  };

  const go = (i: number, smooth = true) => {
    const track = ref.current;
    const slide = track?.children[i] as HTMLElement | undefined;
    if (!track || !slide) return;
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    track.scrollTo({ left: slide.offsetLeft, behavior: smooth && !still ? "smooth" : "instant" });
  };

  /** The next (1) or previous (-1) slide; past an end it goes round. */
  const step = (by: 1 | -1) => {
    const count = ref.current?.children.length ?? 0;
    if (count === 0) return;
    const from = performance.now() < aim.current.until ? aim.current.slide : active;
    const to = (from + by + count) % count;
    aim.current = { slide: to, until: performance.now() + 700 };
    go(to);
  };

  return { ref, active, onScroll, go, step };
}

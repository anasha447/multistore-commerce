"use client";

// A muted, looping video that downloads and plays only while it is on screen (ADR-0016, third amendment).
// Before, every product page started a 5.9 MB video and the What-is-Mate page six at once, wherever the
// visitor was looking. With reduced motion asked for, it shows its first frame and does not play.
import { useEffect, useRef } from "react";

type Props = { src: string; className?: string; "aria-label"?: string };

export function LazyVideo({ src, className, "aria-label": label }: Props) {
  const ref = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    const video = ref.current;
    if (!video) return;
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const watcher = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          if (!video.src) video.src = src;
          if (!still) video.play().catch(() => {});
        } else if (!video.paused) {
          video.pause();
        }
      },
      { rootMargin: "200px 0px", threshold: 0.1 },
    );
    watcher.observe(video);
    return () => watcher.disconnect();
  }, [src]);

  return <video ref={ref} muted loop playsInline preload="none" aria-label={label} className={className} />;
}

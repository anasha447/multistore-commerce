"use client";

// A muted, looping video that downloads and plays only while it is on screen (ADR-0016, third amendment).
// Before, every product page started a 5.9 MB video and the What-is-Mate page six at once, wherever the
// visitor was looking. With reduced motion asked for, it shows its first frame and does not play.
//
// Videos that share a `queue` download one after another in `position` order, starting when any of them comes
// near the screen: the next one starts only once the one before can show its first frame (or failed). So step 5
// never appears before step 4, even when all six are on screen at once (ADR-0016, thirty-second amendment).
import { useEffect, useRef } from "react";

type Props = { src: string; className?: string; "aria-label"?: string; queue?: string; position?: number };

interface Queue {
  next: number;
  members: number;
  started: boolean;
  waiting: Map<number, () => void>;
}
const queues = new Map<string, Queue>();

/** Starts the waiting video whose turn it is, if any. */
function kick(q: Queue) {
  if (!q.started) return;
  const start = q.waiting.get(q.next);
  if (start) {
    q.waiting.delete(q.next);
    start();
  }
}

export function LazyVideo({ src, className, "aria-label": label, queue, position = 0 }: Props) {
  const ref = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    const video = ref.current;
    if (!video) return;
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    let seen = false;
    const play = () => {
      if (seen && !still && video.src) video.play().catch(() => {});
    };

    let q: Queue | undefined;
    if (queue) {
      q = queues.get(queue);
      if (!q) {
        q = { next: 0, members: 0, started: false, waiting: new Map() };
        queues.set(queue, q);
      }
      q.members++;
      const own = q;
      const start = () => {
        // a browser that saves data may not fetch until a video plays: the queue never waits on one for long
        const slow = window.setTimeout(() => done(), 8000);
        const done = () => {
          window.clearTimeout(slow);
          video.removeEventListener("loadeddata", done);
          video.removeEventListener("error", done);
          if (own.next === position) own.next++;
          kick(own);
          play();
        };
        video.addEventListener("loadeddata", done);
        video.addEventListener("error", done);
        video.preload = "auto";
        video.src = src;
        video.load();
      };
      if (position < q.next) start(); // its turn has passed (shown before, now from the cache)
      else q.waiting.set(position, start);
    }

    const watcher = new IntersectionObserver(
      ([entry]) => {
        seen = entry.isIntersecting;
        if (seen) {
          if (q) {
            q.started = true;
            kick(q);
          } else if (!video.src) {
            video.src = src;
          }
          play();
        } else if (!video.paused) {
          video.pause();
        }
      },
      { rootMargin: "200px 0px", threshold: 0.1 },
    );
    watcher.observe(video);
    return () => {
      watcher.disconnect();
      if (q && queue) {
        q.waiting.delete(position);
        if (--q.members === 0) queues.delete(queue);
      }
    };
  }, [src, queue, position]);

  return <video ref={ref} muted loop playsInline preload="none" aria-label={label} className={className} />;
}

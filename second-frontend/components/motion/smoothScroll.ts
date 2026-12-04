// One smooth scroll for the whole page. The hero and the flight log are both scrubbed by the scroll; two Lenis
// instances would fight over it, so they share this one. Loaded on demand (GSAP and Lenis stay out of the first
// bundle), counted: the first user starts it, the last one to leave stops it.

import type { gsap as GsapType } from "gsap";
import type { ScrollTrigger as ScrollTriggerType } from "gsap/ScrollTrigger";

export interface Motion {
  gsap: typeof GsapType;
  ScrollTrigger: typeof ScrollTriggerType;
}

let shared: Promise<Motion & { stop: () => void }> | null = null;
let users = 0;

async function start(): Promise<Motion & { stop: () => void }> {
  const [{ gsap }, { ScrollTrigger }, { default: Lenis }] = await Promise.all([
    import("gsap"),
    import("gsap/ScrollTrigger"),
    import("lenis"),
  ]);
  gsap.registerPlugin(ScrollTrigger);
  const lenis = new Lenis({ lerp: 0.1 });
  lenis.on("scroll", ScrollTrigger.update);
  const tick = (time: number) => lenis.raf(time * 1000);
  gsap.ticker.add(tick);
  gsap.ticker.lagSmoothing(0);
  return {
    gsap,
    ScrollTrigger,
    stop: () => {
      gsap.ticker.remove(tick);
      lenis.destroy();
    },
  };
}

/** Join the page's smooth scroll; call the returned `release` when done (it is safe to call more than once). */
export async function acquireMotion(): Promise<{ motion: Motion; release: () => void }> {
  users += 1;
  shared ??= start();
  const motion = await shared;
  let released = false;
  return {
    motion,
    release: () => {
      if (released) return;
      released = true;
      users -= 1;
      if (users === 0 && shared) {
        shared.then((m) => m.stop());
        shared = null;
      }
    },
  };
}

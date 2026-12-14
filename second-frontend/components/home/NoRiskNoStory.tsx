/* eslint-disable @next/next/no-img-element */
"use client";

// Chapter between the hero and the flight log: "TWO WORLDS — ONE DOSE", the road and the sky. The panel holds still for a screen while two
// heads come in from the sides of the screen as the page scrolls: on the left the founder bare-headed, on the right
// in the Adventure Dose helmet, facing each other. The back of each head stays past the edge (the photos are cut
// there, about three quarters of the head shows). Once the panel is in place the words arrive letter by letter,
// each letter flipping up out of its line; a short orange rule opens between the two pairs, and DOSE, drawn in
// outline, fills with orange from left to right. Before the panel lets go, the heads draw back and the words lift
// away. The flight log lies under this whole section, so its contour field is the one background of both. When the
// heads and words are gone, its glider comes down from above to the middle of the screen, then the photos appear,
// and the next scroll starts the flight.
// Without JavaScript, or with reduced motion, it is the finished frame: heads in, words shown.

import { useEffect, useRef } from "react";
import { acquireMotion } from "@/components/motion/smoothScroll";
import "./no-risk.css";

// cut out of public/assets/lef-side.webp and right-side.webp, each cut through the head a quarter of the way in from
// its back, so the picture's outer edge (set on the screen's edge) hides the back of the head
const FACES = {
  left: { src: "/home/face-left.webp", width: 570, height: 1259 },
  right: { src: "/home/face-right.webp", width: 671, height: 1259 },
};

/** One word, a span per letter so the letters can move on their own. */
function Word({ text }: { text: string }) {
  return (
    <span className="nr-word" aria-hidden="true">
      {[...text].map((ch, i) => (
        <span key={i} className="nr-ch">
          {ch}
        </span>
      ))}
    </span>
  );
}

export function NoRiskNoStory() {
  const rootRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const root = rootRef.current;
    if (!root || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let cancelled = false;
    let teardown = () => {};

    void (async () => {
      const { motion, release } = await acquireMotion();
      if (cancelled) {
        release();
        return;
      }
      const { gsap, ScrollTrigger } = motion;
      const q = gsap.utils.selector(root);
      root.classList.add("is-live");

      // the order differs by layout. Desktop: the heads come in as the panel arrives and the words land between them.
      // Phone (words above, heads below): the words come first and set the scene, then the heads come in while the
      // panel holds still. Each layout has its own copy of this section, so the copy knows which one it is in.
      const phone = !root.closest(".dk");
      const vh = () => window.innerHeight;
      const at = phone
        ? { words: "top 45%", headsFrom: "top top", headsTo: () => `top -${vh() * 0.45}`, outFrom: () => `top -${vh() * 0.6}` }
        : { words: "top 30%", headsFrom: "top bottom", headsTo: "top top", outFrom: () => `top -${vh() * 0.4}` };

      // the flight log lies under this section (no-risk.css) and starts flying as the hold ends; its map (route,
      // photos, glider) stays hidden while the heads and words are here, and fades in as they clear
      const fl = root.nextElementSibling;
      const flStage = fl?.querySelector<HTMLElement>(".fl-stage");
      const flightAt = () => (flStage ? parseFloat(getComputedStyle(flStage).top) || 0 : 0);

      const ctx = gsap.context(() => {
        // the heads: from beyond the edges to their places, with a little lag
        gsap
          .timeline({ scrollTrigger: { trigger: root, start: at.headsFrom, end: at.headsTo, scrub: 1.2 } })
          .fromTo(q(".nr-face-left"), { xPercent: -62 }, { xPercent: 0, ease: "power2.out" }, 0)
          .fromTo(q(".nr-face-right"), { xPercent: 62 }, { xPercent: 0, ease: "power2.out" }, 0);

        // the words: the letters flip up, pair by pair; the rule opens between them; STORY fills with orange
        const flip = (sel: string) => ({
          targets: q(sel),
          from: { yPercent: 70, rotateX: -95, opacity: 0 },
          to: { yPercent: 0, rotateX: 0, opacity: 1, duration: 0.7, ease: "back.out(1.6)", stagger: 0.045 },
        });
        const one = flip(".nr-pair-1 .nr-ch");
        const two = flip(".nr-pair-2 .nr-ch");
        const words = gsap
          .timeline({ paused: true })
          .fromTo(one.targets, one.from, one.to)
          .fromTo(q(".nr-rule"), { scaleX: 0 }, { scaleX: 1, duration: 0.5, ease: "power3.inOut" }, "-=0.25")
          .fromTo(two.targets, two.from, two.to, "-=0.2")
          .fromTo(
            q(".nr-fill"),
            { clipPath: "inset(0 100% 0 0)" },
            { clipPath: "inset(0 0% 0 0)", duration: 0.8, ease: "power2.inOut" },
            "-=0.1",
          );
        gsap.timeline({
          scrollTrigger: {
            trigger: root,
            start: at.words,
            onEnter: () => words.play(),
            onLeaveBack: () => words.reverse(),
          },
        });

        // the hand-off: before the panel lets go, the heads draw back past the edges and the words lift away, so
        // only the contour field is left; it runs straight on into the flight log's map below
        const exit = gsap.timeline({
          scrollTrigger: { trigger: root, start: at.outFrom, end: () => `bottom bottom+=${flightAt()}`, scrub: 0.6, invalidateOnRefresh: true },
        });
        exit
          .to(q(".nr-face-left .nr-face-in"), { xPercent: -45, opacity: 0, ease: "power1.in" }, 0)
          .to(q(".nr-face-right .nr-face-in"), { xPercent: 45, opacity: 0, ease: "power1.in" }, 0)
          .to(q(".nr-title"), { yPercent: -35, opacity: 0, ease: "power1.in" }, 0.1);
        // once they are gone, the glider comes down from above the screen to its place in the middle, and then the
        // photos and the route appear around it (flight.css reads these two values)
        if (fl instanceof HTMLElement) {
          exit
            .fromTo(fl, { "--fl-arrive": 0 }, { "--fl-arrive": 1, duration: 0.45, ease: "power2.out" }, 0.6)
            .fromTo(fl, { "--fl-reveal": 0 }, { "--fl-reveal": 1, duration: 0.3, ease: "power1.out" }, 0.95);
        }
      }, root);
      // going live lays the flight log under this section (no-risk.css): every scroll position after it moves
      ScrollTrigger.refresh();

      teardown = () => {
        ctx.revert();
        root.classList.remove("is-live");
        release();
      };
    })();

    return () => {
      cancelled = true;
      teardown();
    };
  }, []);

  return (
    <section ref={rootRef} className="nr" aria-labelledby="nr-title">
      <div className="nr-pin">
        <div className="nr-pattern" aria-hidden="true" />
        <div className="nr-face nr-face-left" aria-hidden="true">
          <div className="nr-face-in">
            <img src={FACES.left.src} width={FACES.left.width} height={FACES.left.height} alt="" decoding="async" />
          </div>
        </div>
        <div className="nr-face nr-face-right" aria-hidden="true">
          <div className="nr-face-in">
            <img src={FACES.right.src} width={FACES.right.width} height={FACES.right.height} alt="" decoding="async" />
          </div>
        </div>
        <h2 id="nr-title" className="nr-title" aria-label="Two worlds, one dose">
          <span className="nr-pair nr-pair-1">
            <Word text="Two" />
            <Word text="Worlds" />
          </span>
          <span className="nr-rule" aria-hidden="true" />
          <span className="nr-pair nr-pair-2">
            <Word text="One" />
            <span className="nr-story" aria-hidden="true">
              <span className="nr-outline">
                <Word text="Dose" />
              </span>
              <span className="nr-fill">Dose</span>
            </span>
          </span>
        </h2>
      </div>
    </section>
  );
}

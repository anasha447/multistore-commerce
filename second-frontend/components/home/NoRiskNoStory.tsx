/* eslint-disable @next/next/no-img-element */
"use client";

// Chapter between the hero and the flight log: "NO RISK / NO STORY". The panel holds still for a screen while two
// faces come in from the sides of the screen, the back of each head staying past the edge (about three quarters of
// the head shows). The faces follow the scroll with a little lag; the two lines rise out of a mask once the panel
// is in place, and an orange stroke is drawn under STORY.
// Without JavaScript, or with reduced motion, it is the finished frame: faces in, words shown.

import { useEffect, useRef } from "react";
import { acquireMotion } from "@/components/motion/smoothScroll";
import "./no-risk.css";

const FACES = { left: "/home/face-left.webp", right: "/home/face-right.webp" };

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
      const { gsap } = motion;
      const q = gsap.utils.selector(root);
      root.classList.add("is-live");

      const ctx = gsap.context(() => {
        // the faces: from beyond the edges to their places while the panel scrolls up and settles
        gsap
          .timeline({ scrollTrigger: { trigger: root, start: "top bottom", end: "top top", scrub: 1.2 } })
          .fromTo(q(".nr-face-left"), { xPercent: -72 }, { xPercent: 0, ease: "power2.out" }, 0)
          .fromTo(q(".nr-face-right"), { xPercent: 72 }, { xPercent: 0, ease: "power2.out" }, 0);

        // the words: each line rises out of its mask, then the stroke under STORY is drawn
        const words = gsap
          .timeline({ paused: true })
          .fromTo(q(".nr-line > span"), { yPercent: 110 }, { yPercent: 0, duration: 0.9, ease: "power4.out", stagger: 0.14 })
          .fromTo(q(".nr-stroke path"), { strokeDashoffset: 1 }, { strokeDashoffset: 0, duration: 0.7, ease: "power2.inOut" }, "-=0.35");
        gsap.timeline({
          scrollTrigger: {
            trigger: root,
            start: "top 30%",
            onEnter: () => words.play(),
            onLeaveBack: () => words.reverse(),
          },
        });
      }, root);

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
          <img src={FACES.left} alt="" decoding="async" />
        </div>
        <div className="nr-face nr-face-right" aria-hidden="true">
          <img src={FACES.right} alt="" decoding="async" />
        </div>
        <h2 id="nr-title" className="nr-title">
          <span className="nr-line">
            <span>No risk</span>
          </span>
          <span className="nr-line">
            <span>
              No{" "}
              <em className="nr-story">
                story
                <svg className="nr-stroke" viewBox="0 0 200 24" preserveAspectRatio="none" aria-hidden="true">
                  <path d="M4 15 C 52 6, 120 4, 196 9 C 150 12, 96 15, 40 20" pathLength={1} />
                </svg>
              </em>
            </span>
          </span>
        </h2>
      </div>
    </section>
  );
}

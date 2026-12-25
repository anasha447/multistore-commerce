"use client";

// The Adventure Dose campaign: a pinned stage the visitor scrolls through (heroScene.ts draws it). It opens on the
// founder's face on the dark field (opens with the helmet on, lifts it after a second, then on and off every 5 s, the cursor trading face and helmet), then the camera
// pulls back to the full figure, the field turns into the dawn mountains around him, and he stands on the slab under
// "ADVENTURE / DOSE", one paraglider on each side.
// GSAP ScrollTrigger turns the scroll into one 0..1 progress (smoothed by `scrub`), Lenis smooths the scroll itself.
// First paint is the still portrait, so there is never an empty frame. Reduced motion or no WebGL: two still frames,
// the face and the landing, without the pin.

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { acquireMotion } from "@/components/motion/smoothScroll";
import type { HeroScene } from "./heroScene";
import "./hero.css";

function canAnimate() {
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return false;
  try {
    return Boolean(document.createElement("canvas").getContext("webgl2"));
  } catch {
    return false;
  }
}

export function HeroExperience() {
  const sectionRef = useRef<HTMLElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const [live, setLive] = useState(false);
  // holds the start-up screen (SiteLoader) until the hero is really there: the scene drawn, or the still frames chosen
  const [held, setHeld] = useState(true);

  useEffect(() => {
    const section = sectionRef.current;
    const canvas = canvasRef.current;
    if (!section || !canvas) return;
    // reduced motion or no WebGL: the two still frames, no pin (a class, not state: nothing else re-renders)
    // the home page's nav (the desktop header, the phone's menu button) waits for the hero to finish: this class lets it in
    const root = document.documentElement;
    const setDone = (done: boolean) => root.classList.toggle("ad-hero-done", done);
    const showStill = () => {
      setHeld(false);
      section.classList.add("is-still");
      setDone(true);
    };
    if (!canAnimate()) {
      showStill();
      return;
    }

    let scene: HeroScene | null = null;
    let progress = 0;
    let loading = false;
    let onScreen = false;
    let cancelled = false;
    let teardownScroll: (() => void) | null = null;

    const sync = () => {
      if (!scene) return;
      if (onScreen && !document.hidden) scene.resume();
      else scene.pause();
    };

    // the scroll: one timeline, scrubbed by the pinned section; the WebGL scene reads the smoothed progress
    const startScroll = async () => {
      const { motion, release } = await acquireMotion();
      if (cancelled) {
        release();
        return;
      }
      const { gsap } = motion;

      const stage = section.querySelector<HTMLElement>(".ad-drop-stage");
      const headerOffset = () => (stage ? parseFloat(getComputedStyle(stage).top) || 0 : 0);
      const q = gsap.utils.selector(section);
      const proxy = { p: 0 };
      const tl = gsap.timeline({
        defaults: { ease: "none" },
        scrollTrigger: {
          trigger: section,
          start: () => `top ${headerOffset()}px`,
          end: "bottom bottom",
          scrub: 0.8,
          invalidateOnRefresh: true,
          // the scroll has reached the end of the scene: the nav comes in; scrolling back into the hero sends it away
          onLeave: () => setDone(true),
          onEnterBack: () => setDone(false),
          onRefresh: (self) => setDone(self.progress >= 1),
        },
        onUpdate: () => {
          progress = proxy.p;
          scene?.setProgress(progress);
        },
      });
      tl.to(proxy, { p: 1, duration: 1 }, 0)
        // scene 1 marks leave as the camera starts to pull back
        .to(q(".ad-hero-mark"), { autoAlpha: 0, duration: 0.08 }, 0.08)
        // scene 3: paragliders over the mountain, the near one faster than the far one
        .fromTo(q(".ad-drop-gliders"), { autoAlpha: 0 }, { autoAlpha: 1, duration: 0.1 }, 0.66)
        .fromTo(q(".ad-glider-near"), { xPercent: -80, yPercent: 40 }, { xPercent: 60, yPercent: -30, duration: 0.42 }, 0.58)
        .fromTo(q(".ad-glider-far"), { xPercent: 60, yPercent: 10 }, { xPercent: -60, yPercent: -20, duration: 0.42 }, 0.58)
        // scene 4: the lockup lands, then the stage fades into the dark page below
        .fromTo(
          q(".ad-drop-stage .ad-drop-lockup span"),
          { yPercent: 110, autoAlpha: 0 },
          { yPercent: 0, autoAlpha: 1, duration: 0.06, stagger: 0.025, ease: "power3.out" },
          0.88,
        )
        .fromTo(q(".ad-drop-fade"), { autoAlpha: 0 }, { autoAlpha: 1, duration: 0.07 }, 0.93);

      teardownScroll = () => {
        tl.scrollTrigger?.kill();
        tl.kill();
        release();
      };
    };

    const start = () => {
      if (loading) return;
      loading = true;
      startScroll();
      import("./heroScene")
        .then(({ startHeroScene }) => startHeroScene(canvas, () => {
          setLive(true);
          setHeld(false);
        }))
        .then((started) => {
          if (cancelled) started?.dispose();
          else if (!started) {
            showStill();
            teardownScroll?.(); // no scene, no pinned scroll
          }
          else {
            scene = started;
            scene.setProgress(progress);
            sync();
          }
        });
    };

    // the page has a phone and a desktop layout, one of them hidden: start only in the one that is shown,
    // and draw only while the stage is on screen and the tab is visible
    const observer = new IntersectionObserver(([entry]) => {
      onScreen = entry.isIntersecting;
      // scrolled past the hero (also on a reload far down the page): the nav belongs on screen
      if (!onScreen && entry.boundingClientRect.bottom <= 0) setDone(true);
      if (onScreen) start();
      else setHeld(false); // nobody sees it: the loader need not wait for a scene that has not started
      sync();
    });
    observer.observe(section);
    document.addEventListener("visibilitychange", sync);

    return () => {
      cancelled = true;
      setDone(false);
      observer.disconnect();
      document.removeEventListener("visibilitychange", sync);
      teardownScroll?.();
      scene?.dispose();
    };
  }, []);

  return (
    <section
      ref={sectionRef}
      className={`ad-drop${live ? " is-live" : ""}`}
      aria-label="Adventure Dose"
      data-loader-hold={held ? "" : undefined}
    >
      <h1 className="sr-only">Adventure Dose</h1>
      <div className="ad-drop-stage">
        <div className="ad-hero-still" aria-hidden="true">
          {/* eslint-disable-next-line @next/next/no-img-element -- a decorative first frame, replaced by WebGL */}
          <img src="/assets/hero-face-cutout.webp" alt="" width={1664} height={1535} fetchPriority="high" />
        </div>
        <canvas ref={canvasRef} className="ad-hero-canvas" aria-hidden="true" />
        <div className="ad-drop-gliders" aria-hidden="true">
          {/* eslint-disable-next-line @next/next/no-img-element -- decorative photo cut-outs over the WebGL sky */}
          <img className="ad-glider ad-glider-far" src="/assets/glider-teal.webp" alt="" width={92} height={95} />
          {/* eslint-disable-next-line @next/next/no-img-element -- decorative photo cut-outs over the WebGL sky */}
          <img className="ad-glider ad-glider-near" src="/assets/glider-red.webp" alt="" width={132} height={123} />
        </div>
        <span className="ad-hero-mark" role="img" aria-label="Adventure Dose" />
        <p className="ad-drop-lockup">
          <span>Adventure</span>
          <span className="ad-drop-dose">Dose</span>
        </p>
        <div className="ad-drop-fade" aria-hidden="true" />
        {/* the way to the shop while there is no nav over the hero: it leaves when the nav comes in (`ad-hero-done`) */}
        <Link className="ad-hero-shop" href="/shop" aria-label="Shop">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d="M5 8h14l1 12.5H4L5 8Z" />
            <path d="M8.5 11V7a3.5 3.5 0 0 1 7 0v4" />
          </svg>
        </Link>
      </div>
      {/* reduced motion or no WebGL: the landing as a second still frame */}
      <div className="ad-drop-landed" aria-hidden="true">
        {/* eslint-disable-next-line @next/next/no-img-element -- a decorative still frame */}
        <img src="/assets/scene-founder-dawn.webp" alt="" width={2752} height={1536} loading="lazy" decoding="async" />
        <p className="ad-drop-lockup is-static">
          <span>Adventure</span>
          <span className="ad-drop-dose">Dose</span>
        </p>
      </div>
    </section>
  );
}

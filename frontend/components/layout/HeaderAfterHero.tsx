"use client";

import { useEffect, useState, type ReactNode } from "react";

/** Holds a second, solid header fixed to the top of the window. It slides in once the hero (`#top`) has
 *  scrolled out of view. On a computer it slides away again when the hero comes back. On a phone it stays, at its full
 *  size, until the page is back at its top, and fades there into the hero's own header, whose logo is in the same place. */
export function HeaderAfterHero({ children }: { children: ReactNode }) {
  const [shown, setShown] = useState(false);

  useEffect(() => {
    const hero = document.getElementById("top");
    if (!hero) return;
    const phone = window.matchMedia("(max-width: 839.98px)");
    let gone = false;
    const hideWhenBack = () => {
      if (!gone && (!phone.matches || window.scrollY <= 2)) setShown(false);
    };
    // the hero counts as gone once its bottom passes under where the header sits
    const io = new IntersectionObserver(
      ([entry]) => {
        gone = !entry.isIntersecting;
        if (gone) setShown(true);
        else hideWhenBack();
      },
      { rootMargin: "-80px 0px 0px 0px" },
    );
    io.observe(hero);
    window.addEventListener("scroll", hideWhenBack, { passive: true });
    return () => {
      io.disconnect();
      window.removeEventListener("scroll", hideWhenBack);
    };
  }, []);

  return (
    <div
      className="header-after-hero"
      data-shown={shown ? "" : undefined}
      inert={!shown}
      aria-hidden={!shown || undefined}
    >
      {children}
    </div>
  );
}

"use client";

import { useEffect, useState, type ReactNode } from "react";

/** Holds a second, solid header fixed to the top of the window. It slides in once the hero (`#top`) has
 *  scrolled out of view and slides away again when the hero comes back, where the hero's own header is. */
export function HeaderAfterHero({ children }: { children: ReactNode }) {
  const [shown, setShown] = useState(false);

  useEffect(() => {
    const hero = document.getElementById("top");
    if (!hero) return;
    // the hero counts as gone once its bottom passes under where the header sits
    const io = new IntersectionObserver(([entry]) => setShown(!entry.isIntersecting), {
      rootMargin: "-80px 0px 0px 0px",
    });
    io.observe(hero);
    return () => io.disconnect();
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

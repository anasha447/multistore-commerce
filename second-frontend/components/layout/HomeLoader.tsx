"use client";

// Coming back to the home page from another page of the site: the winged helmet covers it until it is fully drawn,
// so the hero is never seen half ready. The page's first load is not its job: SiteLoader already covers that, and
// this renders nothing then. Same end as SiteLoader: the shown hero holds no more (`data-loader-hold`), the page's
// pictures and fonts are there, and never more than 8 s.
import { useEffect, useState, useSyncExternalStore } from "react";
import { Craft } from "./SiteLoader";
import "./site-loader.css";

const MIN = 400; // shorter than this would be a flash
const MAX = 8000;
const FADE = 300; // site-loader.css, .ad-home-loader

const noop = () => () => {};

function ready() {
  for (const el of document.querySelectorAll("[data-loader-hold]")) if (el.getClientRects().length) return false;
  for (const img of document.images) if (img.loading !== "lazy" && !img.complete && img.getClientRects().length) return false;
  return !document.fonts || document.fonts.status === "loaded";
}

export function HomeLoader() {
  // while hydrating the first load this is false; on a move inside the site there is no server snapshot: true at once
  const moved = useSyncExternalStore(noop, () => true, () => false);
  const [stage, setStage] = useState<"shown" | "leaving" | "gone">(moved ? "shown" : "gone");

  useEffect(() => {
    if (stage === "gone") return;
    if (stage === "leaving") {
      const timer = setTimeout(() => setStage("gone"), FADE);
      return () => clearTimeout(timer);
    }
    const from = performance.now();
    const timer = setInterval(() => {
      const waited = performance.now() - from;
      if (waited >= MAX || (waited >= MIN && ready())) setStage("leaving");
    }, 100);
    return () => clearInterval(timer);
  }, [stage]);

  if (stage === "gone") return null;
  return (
    <div className={`ad-home-loader${stage === "leaving" ? " is-done" : ""}`} role="status">
      <Craft />
      <span className="adl-sr">Loading…</span>
    </div>
  );
}

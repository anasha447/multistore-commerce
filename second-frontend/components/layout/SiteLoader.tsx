// The start-up screen: a takeoff. The winged helmet beats its wings over the dark field; when the page is ready it
// climbs out of frame and the field lifts away like a curtain.
//
// It is plain server-rendered markup with a small inline script, so it is on screen in the first paint, before
// React or any bundle arrives, and covers the page until all of these are true:
//   - the window has loaded (images, styles, scripts) and the fonts are ready;
//   - nothing shown in the page still marks itself `data-loader-hold` (the hero does, until its scene is drawn or
//     its still frames are chosen; a hidden layout's hero is ignored);
//   - the first visit of this tab has flown at least 2.4 s.
// Only that entry is the full field. A later full load of a page shows just the helmet on the page's
// own dark; moving between pages inside the site shows it through RouteLoader (app/loading.tsx).
// It never waits more than 8 s. If the script cannot run, CSS hides it after 9 s; without JavaScript it is not shown
// at all. Reduced motion gets a still helmet and a short wait.
import { preload } from "react-dom";
import "./site-loader.css";

// Runs before the loader is parsed: the first page of a visit (this tab) is the entry, everything after a return.
// It also applies the rider's saved light or dark choice (ThemeToggle) before anything is drawn, on every page.
const VISIT_SCRIPT = `(function(){var d=document.documentElement,v="entry";try{if(sessionStorage.getItem("ad-loader-seen"))v="return";sessionStorage.setItem("ad-loader-seen","1");}catch(e){}d.setAttribute("data-ad-visit",v);try{var t=localStorage.getItem("ad-theme");if(t==="light"||t==="dark")d.setAttribute("data-theme",t);}catch(e){}})();`;

const LOADER_SCRIPT = `(function(){
var el=document.getElementById("site-loader");if(!el)return;
var t0=performance.now(),reduce=matchMedia("(prefers-reduced-motion: reduce)").matches;
var entry=document.documentElement.getAttribute("data-ad-visit")!=="return";
var MIN=reduce?400:entry?2400:0,MAX=8000,done=false;
var loaded=document.readyState==="complete";
if(!loaded)addEventListener("load",function(){loaded=true;},{once:true});
var fonts=!document.fonts;if(document.fonts)document.fonts.ready.then(function(){fonts=true;},function(){fonts=true;});
function held(){var h=document.querySelectorAll("[data-loader-hold]");for(var i=0;i<h.length;i++)if(h[i].getClientRects().length)return true;return false;}
function finish(){
if(done)return;done=true;
el.classList.add("is-done");el.setAttribute("aria-hidden","true");
setTimeout(function(){el.classList.add("is-gone");},reduce||!entry?400:1300);
}
(function tick(){
var t=performance.now()-t0;
if(t>=MAX||(loaded&&fonts&&t>=MIN&&!held()))return finish();
setTimeout(tick,100);
})();
})();`;

/** The winged helmet in three parts (left wing, helmet, right wing), each cut from the logo, so the wings can beat. */
export function Craft({ className = "" }: { className?: string }) {
  return (
    <div className={`adl-craft ${className}`} aria-hidden="true">
      <span className="adl-part adl-wing-l" />
      <span className="adl-part adl-helmet" />
      <span className="adl-part adl-wing-r" />
    </div>
  );
}

export function SiteLoader() {
  // the helmet is drawn by masking with the logo: ask for it before anything else on the page
  preload("/logo/logo.webp", { as: "image", fetchPriority: "high" });
  return (
    <>
      <script dangerouslySetInnerHTML={{ __html: VISIT_SCRIPT }} />
      <noscript>
        <style>{`.ad-loader{display:none!important}`}</style>
      </noscript>
      {/* suppressHydrationWarning: the script adds classes to this element before React hydrates it */}
      <div id="site-loader" className="ad-loader" role="status" suppressHydrationWarning>
        <div className="adl-field" aria-hidden="true" />
        <div className="adl-flight">
          <Craft />
        </div>
        <span className="adl-sr">Loading Adventure Dose…</span>
      </div>
      <script dangerouslySetInnerHTML={{ __html: LOADER_SCRIPT }} />
    </>
  );
}

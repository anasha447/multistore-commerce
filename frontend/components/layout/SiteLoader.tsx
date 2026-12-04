// The start-up screen: Matessa's gourd fills with mate while the page loads, then lifts away.
//
// It is plain server-rendered markup with a small inline script, so it is on screen in the first paint,
// before React or any bundle arrives, and covers the page until all of these are true:
//   - the window has loaded (images, styles, scripts) and the fonts are ready;
//   - nothing shown in the page still marks itself `data-loader-hold` (the home hero does, until its 3D pouch
//     has drawn its first frame, or at once on devices that get the flat pouch);
//   - the first visit of this tab has shown one full pour.
// Only that entry is the full green screen. A later full load of a page shows just the gourd, on the page's own
// cream; moving between pages inside the site shows the same gourd through RouteLoader (app/loading.tsx).
// It never waits more than 8 s. If the script cannot run, CSS hides it after 9 s; without JavaScript it is
// not shown at all. Reduced motion gets a still logo and a short wait.
import { preload } from "react-dom";
import "./site-loader.css";

// Runs before the loader is parsed: the first page of a visit (this tab) is the entry, everything after a return.
const VISIT_SCRIPT = `(function(){var v="entry";try{if(sessionStorage.getItem("mtsa-loader-seen"))v="return";sessionStorage.setItem("mtsa-loader-seen","1");}catch(e){}document.documentElement.setAttribute("data-mtsa-visit",v);})();`;

const LOADER_SCRIPT = `(function(){
var el=document.getElementById("site-loader");if(!el)return;
var t0=performance.now(),reduce=matchMedia("(prefers-reduced-motion: reduce)").matches;
var entry=document.documentElement.getAttribute("data-mtsa-visit")!=="return";
var MIN=reduce?400:entry?2200:0,MAX=8000;
var loaded=document.readyState==="complete";
if(!loaded)addEventListener("load",function(){loaded=true;},{once:true});
var fonts=!document.fonts;if(document.fonts)document.fonts.ready.then(function(){fonts=true;},function(){fonts=true;});
function held(){var h=document.querySelectorAll("[data-loader-hold]");for(var i=0;i<h.length;i++)if(h[i].getClientRects().length)return true;return false;}
function finish(){
if(el.classList.contains("is-done"))return;
el.classList.add("is-done");el.setAttribute("aria-hidden","true");
setTimeout(function(){el.classList.add("is-gone");},reduce||!entry?400:1100);
}
(function tick(){
var t=performance.now()-t0;
if(t>=MAX||(loaded&&fonts&&t>=MIN&&!held()))return finish();
setTimeout(tick,100);
})();
})();`;

export function SiteLoader() {
  // the gourd is drawn by masking with the logo: ask for it before anything else on the page
  preload("/brand/logo-cream.webp", { as: "image", fetchPriority: "high" });
  return (
    <>
      <script dangerouslySetInnerHTML={{ __html: VISIT_SCRIPT }} />
      <noscript>
        <style>{`.site-loader{display:none!important}`}</style>
      </noscript>
      {/* suppressHydrationWarning: the script adds classes to this element before React hydrates it */}
      <div id="site-loader" className="site-loader" role="status" suppressHydrationWarning>
        <div className="sl-mark" aria-hidden="true">
          <span className="sl-ghost" />
          <span className="sl-fill">
            <span className="sl-liquid" />
          </span>
          <span className="sl-shine" />
        </div>
        <span className="sl-word" aria-hidden="true">
          Matessa
        </span>
        <span className="sl-sr">Loading Matessa…</span>
      </div>
      <script dangerouslySetInnerHTML={{ __html: LOADER_SCRIPT }} />
    </>
  );
}

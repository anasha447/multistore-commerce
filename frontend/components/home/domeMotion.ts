// How the "Who Drinks Mate?" dome moves (DomeGallery.tsx).
//
// A finger has two things it may want: to turn the dome, or to scroll the page.
//  - a quick up or down swipe is the page's: the browser scrolls it, with its own glide;
//  - so is any up or down swipe once the dome is at its top or bottom edge;
//  - a slower one turns the dome, and what is left when the edge is reached moves the page, in the same stroke;
//  - sideways always turns the dome.
// A mouse drag only turns the dome; the wheel is never touched, so it scrolls the page.

/** How far the dome tips up and down, in degrees. */
const EDGE = 15;
/** Finger or mouse pixels for one degree. */
const PX_PER_DEG = 18;
/** Faster than this (px/ms) at the start, an up or down swipe belongs to the page. */
const QUICK = 0.45;
/** How quickly the dome catches up (ms): close behind the finger, then a long soft glide. */
const FOLLOW = 55;
const GLIDE = 280;

const clamp = (v: number, a: number, b: number) => Math.min(Math.max(v, a), b);

/** Starts the movement and returns how to stop it. `moved` tells the tiles a drag from a tap. */
export function domeMotion(stage: HTMLElement, sphere: HTMLElement, moved: { current: boolean }): () => void {
  const calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const rot = { x: 0, y: 0 };
  const target = { x: 0, y: 0 };
  let dragging = false;

  // ── the dome: drawn only while it moves ──
  let raf = 0;
  let last = 0;
  const draw = () => {
    sphere.style.transform = `translateZ(calc(var(--radius) * -1)) rotateX(${rot.x}deg) rotateY(${rot.y}deg)`;
  };
  const frame = (now: number) => {
    // by time, not by frame: the same movement on a 60 Hz and a 120 Hz screen
    const part = 1 - Math.exp(-Math.min(now - last, 50) / (dragging || calm ? FOLLOW : GLIDE));
    last = now;
    rot.x += (target.x - rot.x) * part;
    rot.y += (target.y - rot.y) * part;
    const there = Math.abs(target.x - rot.x) < 0.004 && Math.abs(target.y - rot.y) < 0.004;
    draw();
    raf = there ? 0 : requestAnimationFrame(frame);
  };
  const wake = () => {
    if (raf) return;
    last = performance.now();
    raf = requestAnimationFrame(frame);
  };
  draw();

  /** Turns the dome by a drag of dx, dy; returns the part of dy that the edge did not let through. */
  const turn = (dx: number, dy: number) => {
    const wanted = target.x - dy / PX_PER_DEG;
    target.x = clamp(wanted, -EDGE, EDGE);
    target.y += dx / PX_PER_DEG;
    wake();
    return (target.x - wanted) * PX_PER_DEG;
  };

  // ── the page: glides on after a stroke that was moving it ──
  let glide = 0;
  const stopPage = () => {
    cancelAnimationFrame(glide);
    glide = 0;
  };
  const glidePage = (speed: number) => {
    let v = speed; // px/ms, as the finger: down is positive
    let t = performance.now();
    const go = (now: number) => {
      const dt = Math.min(now - t, 50);
      t = now;
      window.scrollBy({ top: -v * dt, behavior: "instant" });
      v *= Math.exp(-dt / 325);
      glide = Math.abs(v) > 0.02 ? requestAnimationFrame(go) : 0;
    };
    stopPage();
    glide = requestAnimationFrame(go);
  };

  // ── one stroke ──
  let x = 0, y = 0, at = 0, vx = 0, vy = 0, far = 0;
  const begin = (cx: number, cy: number) => {
    x = cx; y = cy; at = performance.now(); vx = 0; vy = 0; far = 0;
  };
  const along = (cx: number, cy: number) => {
    const now = performance.now();
    const dx = cx - x;
    const dy = cy - y;
    const dt = Math.max(now - at, 1);
    // a moving average: one uneven event does not decide the throw
    vx += (dx / dt - vx) * 0.4;
    vy += (dy / dt - vy) * 0.4;
    x = cx; y = cy; at = now;
    far += Math.hypot(dx, dy);
    return { dx, dy };
  };
  const release = () => {
    dragging = false;
    if (performance.now() - at > 80) { vx = 0; vy = 0; } // held still before letting go
    // the click that follows a drag must not open a photo
    setTimeout(() => { moved.current = false; }, 120);
  };
  const throwDome = (alsoUpDown: boolean) => {
    if (calm) return;
    target.y += clamp(vx, -1.6, 1.6) * 22;
    if (alsoUpDown) target.x = clamp(target.x - clamp(vy, -0.8, 0.8) * 8, -EDGE, EDGE);
    wake();
  };

  // ── mouse and pen ──
  let mouse: number | null = null;
  const pointerDown = (e: PointerEvent) => {
    if (e.pointerType === "touch" || e.button !== 0) return;
    mouse = e.pointerId;
    begin(e.clientX, e.clientY);
  };
  const pointerMove = (e: PointerEvent) => {
    if (e.pointerId !== mouse) return;
    const { dx, dy } = along(e.clientX, e.clientY);
    if (!moved.current) {
      if (far < 6) return;
      moved.current = true;
      dragging = true;
      // only once it is a drag: a captured pointer would swallow the click that opens a photo
      try { stage.setPointerCapture(e.pointerId); } catch { /* the pointer is already gone: nothing to hold */ }
    }
    turn(dx, dy);
  };
  const pointerEnd = (e: PointerEvent) => {
    if (e.pointerId !== mouse) return;
    mouse = null;
    if (!dragging) return;
    release();
    throwDome(true);
  };

  // ── fingers ──
  let stroke: "none" | "new" | "dome" = "none";
  let pageMoved = false;
  const touchStart = (e: TouchEvent) => {
    stopPage();
    if (e.touches.length !== 1) { stroke = "none"; dragging = false; return; } // two fingers: the browser's zoom
    stroke = "new";
    pageMoved = false;
    begin(e.touches[0].clientX, e.touches[0].clientY);
  };
  const touchMove = (e: TouchEvent) => {
    if (stroke === "none") return;
    const { dx, dy } = along(e.touches[0].clientX, e.touches[0].clientY);
    if (stroke === "new") {
      if (dx === 0 && dy === 0) return;
      const upDown = Math.abs(dy) > Math.abs(dx);
      // a finger going down tips the dome towards -EDGE, going up towards +EDGE
      const atEdge = dy > 0 ? target.x <= -EDGE + 0.01 : target.x >= EDGE - 0.01;
      if (!e.cancelable || (upDown && (atEdge || Math.abs(vy) / 0.4 > QUICK))) {
        stroke = "none"; // not prevented: the browser scrolls the page with this finger
        return;
      }
      stroke = "dome";
      dragging = true;
    }
    if (e.cancelable) e.preventDefault();
    if (far > 6) moved.current = true;
    const left = turn(dx, dy);
    pageMoved = left !== 0;
    if (pageMoved) window.scrollBy({ top: -left, behavior: "instant" });
  };
  const touchEnd = () => {
    if (stroke !== "dome") { stroke = "none"; return; }
    stroke = "none";
    release();
    const flick = Math.abs(vy) > 0.6 && Math.abs(vy) > Math.abs(vx) * 1.3;
    if (pageMoved || flick) glidePage(clamp(vy, -4, 4));
    throwDome(!pageMoved && !flick);
  };

  stage.addEventListener("pointerdown", pointerDown);
  stage.addEventListener("pointermove", pointerMove);
  stage.addEventListener("pointerup", pointerEnd);
  stage.addEventListener("pointercancel", pointerEnd);
  stage.addEventListener("touchstart", touchStart, { passive: true });
  stage.addEventListener("touchmove", touchMove, { passive: false });
  stage.addEventListener("touchend", touchEnd);
  stage.addEventListener("touchcancel", touchEnd);
  // any new touch or wheel, anywhere, takes the page back from the glide
  window.addEventListener("touchstart", stopPage, { passive: true });
  window.addEventListener("wheel", stopPage, { passive: true });

  return () => {
    cancelAnimationFrame(raf);
    stopPage();
    stage.removeEventListener("pointerdown", pointerDown);
    stage.removeEventListener("pointermove", pointerMove);
    stage.removeEventListener("pointerup", pointerEnd);
    stage.removeEventListener("pointercancel", pointerEnd);
    stage.removeEventListener("touchstart", touchStart);
    stage.removeEventListener("touchmove", touchMove);
    stage.removeEventListener("touchend", touchEnd);
    stage.removeEventListener("touchcancel", touchEnd);
    window.removeEventListener("touchstart", stopPage);
    window.removeEventListener("wheel", stopPage);
  };
}

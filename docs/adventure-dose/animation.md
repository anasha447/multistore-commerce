Build the interactive zero-scroll hero and scroll-driven campaign experience for **ADVENTURE DOSE** in Next.js (App Router, TypeScript), using **Three.js / WebGL (custom GLSL shaders)**, **GSAP + ScrollTrigger**, and **Lenis** smooth scrolling.

### 1. Design System & Brand Tokens
- **Display Font:** `"Sprintura"` (`/design/sprintura.otf`, uppercase, `letter-spacing: 0.02em`)
- **Action / UI Font:** `Barlow Condensed` (buttons, prices, nav)
- **Body / Mono:** `Barlow` & `JetBrains Mono` (telemetry cues, labels)
- **Color Palette:**
  - Light Blueprint Canvas (0% Scroll): `#EEF1F4`
  - Base Dark BG: `#0E1116`
  - Dark Page BG: `#14171C`
  - Dark Surface: `#1C2128`
  - Primary Text: `#14171C` (light hero) / `#EEF1F4` (dark world)
  - Secondary Text: `#5A6675` (light hero) / `#939384` (dark world)
  - Accent Highlight: `#FF6B1A`
  - Action Orange (Hover / Active): `#FF7E33`
  - Calm Accent / Alpine Blue: `#4A89A8`

### 2. Required User Assets (ONLY 2 Files)
Do NOT require extra image files for the background, mountains, wireframe, or paragliders—generate all of those procedurally in Three.js / GLSL. Only wire these 2 user-supplied assets in `/public/design/`:
- `portraitFace`: `/design/hero-face.png` (founder front-facing portrait, transparent background or clean `#EEF1F4`)
- `helmetSolid`: `/design/hero-helmet.png` (exact straight-on front view of the Adventure Dose helmet, transparent background, aligned to the portrait head)
- *(Optional override)* `wideFounderPhoto`: `null` (leave a clean optional config hook so a full-body outdoor photo can optionally be dropped in later, but build the full experience to work realistically with only `portraitFace` and `helmetSolid`).

### 3. Procedurally Generated Visual Elements (Build in Three.js / GLSL)
Generate these elements in code with realistic lighting, depth, and clean brand styling:
1. **Adventure Dose Mountain-Wave Pattern (2D Blueprint Layer):** Procedurally render sharp, crisp topographic mountain-ridge contour lines in a shader/SVG layer across the full viewport (matching an angular alpine contour aesthetic, thin dark lines at `0.09` opacity on `#EEF1F4`).
2. **Procedural Helmet Wireframe Dome:** Automatically derive a translucent 3D wireframe mesh/grid confined to the exact silhouette of `helmetSolid` (using a curved 3D helmet proxy geometry or an edge-detected/UV-warped quad grid masked by `helmetSolid`'s alpha channel).
3. **Realistic 3D Rocky Mountain Range & Alpine Sky:** Build a high-detail Three.js displaced terrain mesh using multi-octave ridged multifractal noise (sharp alpine rock peaks, craggy ridges, procedural rock triplanar/slope shading blending dark basalt `#1C2128`, slate rock `#5A6675`, snow highlights `#EEF1F4`, and atmospheric depth fog) beneath a realistic procedural alpine blue sky dome (`#4A89A8` zenith gradient with warm late-afternoon directional sunlight and subtle cloud wisps).
4. **Two Animated 3D Paragliders:** Build two clean, realistic lightweight 3D paraglider rigs (curved ribbed wing canopies in matte black and `#FF6B1A` orange with subtle suspension lines and pilot silhouettes) flying smoothly in the upper sky at different depths and speeds.

---

### 4. Scene 1 — Zero Scroll (0% Progress): Dual-Layer Hard-Edged Liquid Helmet Reveal
Pin a full-viewport (`100svh`) WebGL canvas at the top of the page.

**Stage & Background:**
- Clean `#EEF1F4` studio canvas overlaid with the procedural **mountain-wave contour lines** at low opacity (`0.08–0.12`), plus subtle cursor parallax (`±10px`).
- Minimal centered **Adventure Dose** header mark at the top.
- Founder's front-facing portrait (`portraitFace`) anchored dead-center with crisp contrast.

**Exact Helmet Shader Mechanics (2-Pass Fluid Pipeline):**
1. **Cursor-Painted Liquid Field (Ping-Pong FBO):**
   - Track pointer position and velocity (`uMouse`, `uVelocity`) into an offscreen fluid/metaball FBO with curl/simplex noise advection and organic decay (`~1.2s–1.8s`).
   - Moving the cursor over the head injects organic liquid blobs that stretch, merge, and momentarily form negative-space cutouts as they move.
2. **Hard-Edged Threshold Cutout (`helmetSolid`):**
   - Sample `maskVal` from the fluid FBO and apply a **razor-sharp threshold** (`smoothstep(0.47, 0.50, maskVal)`)—NOT a soft blurry gradient—so `helmetSolid` cuts cleanly over the face and hair.
   - When the cursor stops or leaves, the liquid field contracts, splits into small detached islands along the edges, and vanishes cleanly back to the bare portrait.
   - **Press-and-Hold:** Holding pointer/touch smoothly floods the liquid mask to reveal the full helmet; releasing lets it break apart and drain.
3. **Procedural Wireframe Ghost Layer (Idle & Companion):**
   - Render the procedural **3D wireframe dome** strictly where the solid helmet is NOT revealed (`1.0 - solidMask`).
   - During idle (zero pointer movement), run a slow, continuous vertical scan wave across the crown of the head so the fine grey geometric grid softly fades in, sweeps across, and fades out—keeping the founder's face clear while signaling interactivity.
   - Keep an ultra-faint (`opacity: 0.08`) contour outline along the lower helmet jawline.
4. **Mobile & Touch Parity:** Support finger drag for the liquid helmet reveal and tap-and-hold to expand.

**UI Overlay at 0% Scroll:**
- **Bottom-Left Quick-Access Product Window:** Dock a sleek floating product card (`bottom: 24px; left: 24px`, `border-radius: 6px`, `#FFFFFF` surface, `1px solid rgba(20,23,28,0.12)`) so shoppers can jump directly to products without scrolling:
  - Product preview thumbnail, uppercase `Sprintura` title, `Barlow Condensed` price, prev/next arrows to cycle 3 featured drops (e.g., AOP Bomber Jacket, Aero Helmet, Technical Tee), and a `#FF6B1A` (`#FF7E33` hover) **"SHOP NOW"** CTA.
- Bottom-right mono cue: `DRAG OVER FACE · SCROLL TO DROP` (`JetBrains Mono`, `11px`, `#5A6675`).

---

### 5. Scene 2 — Scroll Transition (10% → 65% Scroll): Blueprint Lines Morph Into 3D Mountains
Bind a single scrubbed GSAP `ScrollTrigger` timeline (`pin: true`, `scrub: 1`, `end: "+=260%"`):
- **Helmet Clear-Out (10% → 25%):** Disable cursor painting, contract any active solid helmet blobs, and dissolve the wireframe dome upward into glowing `#FF6B1A` scan-line particles.
- **Pattern → Real 3D Mountain Morph (15% → 65%):**
  - Extrude the flat 2D black mountain-wave contour lines into 3D wireframe elevation ridges as the `#EEF1F4` canvas cross-fades into the realistic alpine sky (`#4A89A8` / `#0E1116` dramatic contrast).
  - Animate a shader transition across the terrain mesh that morphs the glowing contour wireframe directly into the solid, lit **3D rocky mountain range** with realistic rock shading and atmospheric fog.
- **Cinematic Camera Pull-Back (20% → 70%):** Pull the Three.js camera smoothly backward and slightly upward so the founder's hero composition sits framed against the vast, dramatic rocky peaks, while the helmet (`helmetSolid`) smoothly repositions and settles in 3D depth at his lower-right side (or crossfades seamlessly into `wideFounderPhoto` if provided).
- **UI Adaptation:** Smoothly collapse the bottom-left Quick-Access Product card into a compact floating pill (`VIEW GEAR ↗`) during the zoom-out.

---

### 6. Scene 3 — Alpine Lockup & Paragliders (65% → 100% Scroll)
- **Full World View:** The camera settles on the dramatic wide rocky mountain overlook under crisp directional sunlight.
- **Live Sky Paragliders:** Both procedural **3D paragliders** glide across the upper alpine sky on separate depth layers—combining scroll parallax with continuous slow ambient flight so the scene stays alive when scrolling stops.
- **Kinetic Typography:** Reveal bold `Sprintura` display text anchored on the left (`BUILT FOR ` + `<span style="color:#FF6B1A">THE DROP</span>` with an animated orange underline sweep) and a primary CTA button, then smoothly unpin into the dark-mode (`#14171C`) e-commerce storefront grid below.

---

### 7. Performance & Architecture
- Cap WebGL pixel ratio at `Math.min(window.devicePixelRatio, 2)` and pause `requestAnimationFrame` via `IntersectionObserver` when scrolled past the hero.
- Sync `Lenis` cleanly with `gsap.ticker` and `ScrollTrigger.update`.
- Respect `@media (prefers-reduced-motion: reduce)` by disabling fluid wobble, wireframe pulse, and ambient paraglider drift, falling back to a crisp hover reveal and scroll crossfade.
- Structure cleanly into modular files: `HeroExperience.tsx`, `fluidMaskPass.ts`, `helmetCompositeShader.ts`, `ProceduralMountains.tsx`, `ProceduralParagliders.tsx`, and `QuickProductDock.tsx`, with clearly exposed tuning constants for mask threshold, fluid decay, terrain height, and lighting.
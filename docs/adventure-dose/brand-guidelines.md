# Adventure Dose: brand guidelines

How Adventure Dose looks and moves on screen. Taken from the storefront's own CSS (`second-frontend/app/adventure.css`,
`globals.css`, `pages.css`, `admin/admin.css`) and the owner's two briefs: `brand_identity.md` (who we are, voice) and
`animation.md` (the hero). Where the three disagree, this file says which value wins and why.

Values marked **decided** are what the code uses or must use. Values marked **proposed** change the CSS and wait for the owner.

---

## 1. The idea in one line

An expedition hub that happens to sell gear: light "blueprint" paper with mountain contour lines, a dark "field" world
of rock and sky, and one hot orange that means *go*.

- **Light world (blueprint):** planning, the founder's face, the map. `#EEF1F4` paper, ink lines.
- **Dark world (field):** the ride, the flight, the shop. `#14171C` and its surfaces The About page is in the dark world too, in either theme (owner's choice), with the contour paper faint behind it.
- **Orange:** the drop, the launch, the buy button. Used little, so it is never ignored.

---

## 2. Colour

### Core (decided, from `:root` in `adventure.css`)

| Token | Hex | Role |
|---|---|---|
| `--accent` | `#FF6B1A` | Drop orange: primary buttons, prices on dark, active tab line, scan lines in motion |
| `--accent-hover` | `#E65A0E` | Pressed primary button |
| `--accent-tint` | `#FFE7D6` | Orange wash behind a highlight on light |
| `--on-accent` | `#3A1500` | Text on orange |
| `--cool` | `#2E9CC4` | Links, focus ring, "in cart" state |
| `--success` | `#3F8F5B` | |
| `--warning` | `#E0A92E` | "Low stock" badge (text `#3A2A00`) |
| `--danger` | `#D24B3E` | |

| Surface | Light (blueprint) | Dark (field, `data-theme="dark"`) |
|---|---|---|
| `--bg-page` | `#EEF1F4` | `#14171C` |
| `--bg-surface` | `#FFFFFF` | `#1C2128` |
| `--bg-raised` | `#F4F6F8` | `#242B33` |
| `--text-primary` | `#14171C` | `#EEF1F4` |
| `--text-secondary` | `#5A6675` | `#9AA7B5` |
| `--border` | `rgba(20,23,28,.12)` | `rgba(238,241,244,.14)` |
| `--scrim` | `rgba(20,23,28,.55)` | `rgba(10,12,15,.6)` |

Deepest background behind everything: `#0B0D10` (body) and `#0E1116` (hero dark base). Promo strip: `#33414F`.

### Hero-only colours (from `animation.md`)

| Name | Hex | Where |
|---|---|---|
| Alpine blue | `#4A89A8` | Sky zenith in the 3D scene only. Not a UI colour. |
| Hero field | `#14171C`, with `#242B33` as a soft light behind the head | The hero background (dark by default) |
| Hero lines | `#9AA7B5` at 20 %, 1 px; `#FF6B1A` at 50 % inside the cursor trail | The thin topographic lines |

### Where the briefs disagree, and what wins

| Thing | `animation.md` | CSS | Decision |
|---|---|---|---|
| Orange hover | `#FF7E33` (lighter) | `#E65A0E` (darker) | **Both, by surface.** On light, press goes darker (`#E65A0E`). On dark, hover goes lighter (`#FF7E33`, 7.1 : 1 on `#14171C`). |
| Calm blue | `#4A89A8` | `#2E9CC4` | **`#2E9CC4` for UI** (links, focus). `#4A89A8` stays a sky colour inside WebGL. |
| Secondary text, dark | `#939384` (olive) | `#9AA7B5` (slate) | **`#9AA7B5`.** It belongs to the slate family of every other grey; olive would read as a mistake. |

### Contrast rules (measured)

| Pair | Ratio | Use |
|---|---|---|
| `#14171C` on `#EEF1F4` | 15.8 | all text |
| `#5A6675` on `#EEF1F4` | 5.2 | secondary text, small OK |
| `#9AA7B5` on `#14171C` | 7.3 | secondary text on dark |
| `#3A1500` on `#FF6B1A` | 5.7 | text on orange buttons |
| `#FF6B1A` on `#14171C` | 6.3 | orange text on dark: OK |
| `#FF6B1A` on `#EEF1F4` / `#FFF` | 2.5 / 2.4 | **never text.** Fills, lines and icons ≥ 24 px only |
| `#2E9CC4` on `#EEF1F4` | 2.8 | **never body text on light.** Links on light use `#14171C` with an orange underline |

**Proposed:** product prices on light cards are orange 20 px text today (2.4 : 1, fails even the large-text rule). Make them
`--text-primary` on light and keep orange on dark.

---

## 3. Type

Four families, each with one job. Never more than two on one card.

| Role | Family | Token | Used for |
|---|---|---|---|
| Display | **Sprintura** (self-hosted, `/design/sprintura.otf`) | `--font-display` | Headings, product names, the hero lockup. Always UPPERCASE, weight 400. |
| Accent display | **Magnetar** (self-hosted, `/design/magnetar.otf`) | none yet | Reserved for one-off moments (a drop name, a number). Not for running text. |
| Action | **Barlow Condensed** 500–700 | `--font-action` | Buttons, prices, tabs, chips. UPPERCASE. |
| Body | **Barlow** 400–700 | `--font-body` | Paragraphs, form text. 16 px, line-height 1.6. |
| Telemetry | **JetBrains Mono** | `--font-mono` | SKUs, counts, badges. 10–12 px, UPPERCASE, tracking .04–.1em. |

Licences: Sprintura is a trademark of ahweproject; Magnetar is by Zachariah Fleming (Adorabowl Design). The owner keeps proof
that both licences allow use on a website.

### Scale in use

| Use | Size | Tracking | Line-height |
|---|---|---|---|
| Hero lockup (proposed) | `clamp(56px, 9vw, 148px)` Sprintura | .02em | 0.92 |
| Page title, desktop | 40 px Sprintura | .02em | 1.1 |
| Section heading | 21 px Sprintura | .02em | 1.15 |
| Product name (card) | 15 px Sprintura | .02em | 1.25 |
| Button | 17 px Barlow Condensed 600 | .09em | 1 |
| Price | 20 px Barlow Condensed 700 | .04em | 1 |
| Tab | 16 px Barlow Condensed 600 | .07em | 1 |
| Body | 16 px Barlow 400 | 0 | 1.6 |
| Small / meta | 12–14 px Barlow | 0 | 1.5 |
| Telemetry | 10–12 px JetBrains Mono | .04–.1em | 1.2 |

The CSS has many in-between sizes (12.5, 13.5, 14.5, 10.5, 9.5 px). New work uses only the sizes above.

---

## 4. Shape, space, depth

- **Radius:** one value, `--radius: 6px`, for everything rectangular. Circles (`50%`) only for avatars and dots. No pills except the hero's `VIEW GEAR ↗` chip.
- **Spacing:** steps of 2, 4, 6, 8, 10, 12, 14, 16, 20, 24, 40, 48 px. Page gutter 16 px on phones. Most gaps are 8 or 12.
- **Tap targets:** at least 44 × 44 px; buttons and inputs 48 px high.
- **Borders over shadows.** Cards are a 1 px `--border`. Shadows only for things that float:
  `--shadow-overlay` (`0 12px 32px rgba(20,23,28,.18)`) for drawers and modals, `0 6px 18px rgba(20,23,28,.16)` for the hero product dock.
- **Focus:** `0 0 0 3px rgba(255,107,26,.25)` plus a 1 px orange edge, or the input border turning `--cool`.
- **Photos:** product images get `filter: saturate(.94) contrast(1.05)`: a touch drier and harder, never glossy.

---

## 5. The pattern and the logo

### Mountain contour pattern (`/logo/pattern.webp`)
Hand-drawn ridge lines, black on white, about one line weight throughout, waves that rise into peaks.

- **On light:** ink at 8–12 % opacity. Never at full black behind text.
- **On dark:** `#EEF1F4` at 6–10 %.
- **In motion (hero):** on the dark field, thin (1 px) topographic lines drift slowly behind the founder's cut-out
  portrait, the same contour language as the helmet livery. Every 7 s he puts the helmet on (crown first, one orange
  scan line on the edge) or takes it off. Where the cursor passes, face and helmet trade places and the lines turn
  orange. The pattern file itself is for print, merch, section backgrounds and the footer.
- **The drop (home page scroll):** a pinned stage, four screens of scroll. The helmet clears and the camera pulls back
  from the face to the full figure (`scene-founder-wide`), the dark field gives way to the mountain through contour
  bands with an orange edge, and the cut-out hands over to `scene-founder-mountain` under `BUILT FOR THE DROP`
  (Sprintura, `#14171C` on the sky). Two paragliders cross the sky, one orange canopy and one `#33414F`. All photos are
  laid in one world measured from the pictures, so each hand-over keeps his head and feet in place.
- Never tinted orange as a large field; an orange contour line is allowed as a single scan line in motion.

### Winged helmet logo (`/logo/logo.webp`, black on transparent)
- Minimum width 32 px on screen; clear space on every side = the height of the visor.
- On dark, use it as a CSS mask filled with `--text-primary` (as `.logo-mark` already does), never an inverted bitmap with a halo.
  The hero is the one exception: there the mark is filled with `--accent` orange, the only warm mark above the face.
- Never stretch, outline, add a gradient or put it on the orange.

### Artwork (`/printed art/`)
Kept for later: prints and collections. Not used in the hero or as decoration.

### Founder photos (`/assets/`)
`hero-face.png.webp` (chest-up, white studio wall) is the hero face; the page uses `hero-face-cutout.webp`, the same
photo with the wall cut out. `scene-founder-wide.png.webp` (full figure, helmet in hand) is used as
`founder-wide-cutout.webp`; `scene-mountain-bg.webp` and `scene-founder-mountain.webp` are the landing.
`helmet-cutout.webp` is `helmet front side.webp` without the backdrop and pedestal. `outdoorPhoto.webp` is kept for later
(about page, expedition log).

---

## 6. Motion

Motion is the brand ("Not passive"), but it always has a reason: show the way in, answer the hand, or move the story.

| Kind | Duration | Easing |
|---|---|---|
| Colour, border, icon state | 120–150 ms | `ease-out` |
| Small movement (press, card lift) | 150–250 ms | `ease-out` |
| Overlays (drawer, modal) | 250–300 ms | `ease-out` in, `ease-in` out |
| Hero intro reveal | 1.1 s | `power3.out` (GSAP) |
| Scroll scenes | scrubbed to scroll (Lenis + ScrollTrigger, `scrub: 1`) | linear to scroll |
| Ambient (contour drift, paragliders, scan line) | continuous, slow: one full cycle ≥ 8 s | none (time-based) |

- Press feedback: `translateY(1px)` and the pressed colour, never a bounce.
- Existing named motions: `wing-float`, `hl-sweep` (highlight sweep), `ad-marquee`, `skel-sweep` (loading), `modal-in`.
- **Reduced motion** (`prefers-reduced-motion: reduce`): no ambient motion at all, no scrub-driven 3D; state changes
  happen at once; the hero shows a still frame with a hover reveal. Every animated part must have this path.
- **Performance:** WebGL pixel ratio at most 2, rendering paused when off-screen, nothing animated with layout properties.

---

## 7. Voice on screen

From `brand_identity.md`, applied to UI words:

- Rider to rider, never corporate: "I" in the founder's story (About, flight log), "we" in the shop and service pages (`brand_identity.md` §5). "Tested at 4,000 m", not "Premium quality".
- Short and physical: altitude, asphalt, wind, launch, drop, field-tested.
- Buttons say the action: `SHOP NOW`, `VIEW GEAR ↗`, `JOIN THE DROP`. Never "Discover", "Elevate", "Curated".
- Telemetry style for small cues: `ALT 2,140 M`, `DROP 03 / 06`.
- No fake urgency: no countdowns or "only 2 left" unless the stock number is real.

---

## 8. Checklist for every new screen

1. Only tokens from section 2; no new hex values without adding them here.
2. Orange appears once or twice per screen, and never as small text on light.
3. Sprintura only uppercase, only for headings and names.
4. Every animation has a reduced-motion version.
5. Tap targets ≥ 44 px; text contrast ≥ 4.5 : 1 (3 : 1 only for text ≥ 24 px).
6. Words pass section 7.

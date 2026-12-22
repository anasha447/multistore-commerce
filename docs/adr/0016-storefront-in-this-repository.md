# ADR-0016: The Matessa storefront lives in this repository

Status: accepted, 24 November 2026

## Context

The documents assumed a backend-only repository. The owner wants the backend checked against the real storefront on every push.

## Decision

`frontend/` holds the Matessa storefront, imported once and tagged `storefront-baseline`. It stays frozen for v1: CI fails a change under `frontend/` that is not a declared storefront change. Adventure stays outside and launches later.

## Consequences

One clone runs the whole shop. Storefront lint findings stay open until the freeze ends, so lint reports and does not block.

## Amendment, 29 November 2026

Security updates of the storefront's build tools change only `frontend/package-lock.json`. The owner allowed them,
so the frozen check leaves that one file out. No source file, setting or `package.json` may change; the storefront
job installs from the new lock file, builds, type-checks and audits it, so a broken update still fails CI.

## Second amendment, 29 November 2026

After a guest order was placed, the checkout page emptied the basket and its own empty-cart guard sent the browser
to `/cart`, overriding the confirmation page (found in Sprint 7). The owner allowed one fix: a flag set when the
order is placed keeps the guard from firing. Only `frontend/components/checkout/CheckoutView.tsx` changed: one flag, set in one place and read in one (six lines with its comment).
The frozen check leaves that file out of the comparison and instead pins it by SHA-256 to the approved
version, so any other change to it still fails CI.

## Third amendment, 30 November 2026

The load test of milestone 9 showed the storefront, not the backend, limits the shop. It asked the API for each product's
images and variants on every visit (about 30 calls per shop page), so 50 shoppers passed the whole-store limit and needed
three CPU cores to render. Every product page also started a 5.9 MB video wherever the visitor was looking, and an API
failure behind a product page showed "not found". The owner allowed a storefront-only fix; the API contract does not change.

- `lib/api/http.ts`: a GET marked `shared`, made on the server without a token, uses Next's data cache for 60 seconds
  under the tag `catalog`. Only catalog reads are marked (`endpoints/categories.ts`, `products.ts`, `images.ts`,
  `variants.ts` for a product's list, `discounts.ts`). Order tracking, cart prices, reviews and everything signed-in are not.
- `app/api/bff/[...path]/route.ts`: after a successful catalog write it expires the tag, so staff see their change at once.
- `lib/server/product.ts`: only a 404 or 400 from the API is "not found"; anything else reaches the new `app/error.tsx`.
- `components/media/LazyVideo.tsx`, used by `CultureBand.tsx` and `WhatIsMateSections.tsx`: a video loads and plays only
  while on screen, and does not play with reduced motion.

Prices and stock on public pages may be up to a minute old; checkout reads them live in the backend, as before. The frozen
check leaves these files out of the comparison and pins each by SHA-256 to its approved version.

## Fourth amendment, 30 November 2026

On a capable device the home page hero drew nothing until the 3D scene had loaded the 3D engine, all six pouch photos
(1.1 MB) and every ingredient cut-out (about 0.7 MB): 2 to 3 seconds of an empty stage on a mobile network. The owner asked
for it to be fixed.

- `components/home/HeroFlavorCycler.tsx`: the shown flavour's pack photo (`public/brand/pack`, WebP) is in the server's HTML
  with high fetch priority, at the size and place of the 3D pouch. The 3D scene fades in over it when ready. Devices without
  3D keep the flat pouch as before.
- `components/home/hero/flavors.ts` and three new files in `public/brand`: the PNG cut-outs as WebP, 505 KB down to 115 KB
  at the same size. The PNG files stay, unused.

The frozen check pins these files like the others.

## Fifth amendment, 30 November 2026

The owner found the fourth amendment's first frame, a flat pack photo with no ingredients, not good enough: the hero should look
like itself from the start. So:

- `components/home/HeroFlavorCycler.tsx`: the first paint, in the server's HTML, is the hero's CSS pouch (shading, float, the
  shown flavour's ingredient cut-outs orbiting), the same view devices without 3D get. Until 3D is ready it holds only the
  shown flavour's images. The 3D scene fades in over it, and it is removed once the fade is done. The photo of the fourth
  amendment is gone.
- `components/home/hero/PouchScene.tsx`: the scene shows once the shown flavour's two pouch photos and its cut-outs have
  loaded; the other flavours load after the first frame. A flavour change waits until that flavour's art has arrived.

## Sixth amendment, 30 November 2026

With the fifth amendment the visitor still saw a flat pouch turn into the 3D one. The owner wants the pouch to appear only as 3D.

- `components/home/HeroFlavorCycler.tsx`: on devices that can run 3D, the first paint is the shown flavour's ingredient cut-outs
  orbiting, with no pouch; the pouch's first appearance is the 3D scene. The flat pouch is drawn only where 3D will not run.
  The 3D engine's download starts while the page starts up (before, after the next frame), and the first flavour's two pack
  photos are requested from the page head (`preload`), so the scene is ready sooner.

## Seventh amendment, 30 November 2026

On a phone, tapping a country in the What-is-Mate consumption map showed its card for a few milliseconds: the tap also fired
the mouse-leave a phone sends right after it. The owner asked that a tap open the card until a tap elsewhere or a scroll.

- `components/what-is-mate/WorldConsumptionMap.tsx`: hover shows the card only for a mouse; a tap opens it and keeps it open;
  a tap anywhere but a country, scrolling the page by more than 24 px, or Escape closes it. The card is kept inside the screen.
  The map's size is unchanged.

## Eighth amendment, 30 November 2026

The owner asked for an animated admin dashboard with three.js, choosing the "living store" concept, plus light motion on the
other admin pages.

- `components/admin/DashboardHero.tsx` and `components/admin/three/IndiaTerrain.tsx`: the dashboard opens on a dark band with
  this month's revenue (counting up), today, this year, orders, average order and the dispatch action, beside India in 3D. Each
  state is a block whose height and colour follow its orders on a log scale; the states rise west to east once on load; drag
  turns it, hover or tap shows a state's count. Without WebGL or with reduced motion: a still ranking of states. This replaces
  the four KPI tiles and the flat India map card.
- `components/admin/CountUp.tsx`, `components/admin/ui.tsx`: KPI numbers count up on every admin page.
- `components/admin/RevealCharts.tsx`, `components/admin/TrendChart.tsx`, `components/admin/ui.tsx`, `app/admin/admin.css`:
  charts draw once when first seen (line traces, rings sweep, bars grow), and stay still with reduced motion.
- `app/admin/page.tsx` uses them. No API change.

## Ninth amendment, 30 November 2026

The owner asked to see the customer's name and email on the admin's single order page, and to move an order's shipping step
from the order list. The order answer gained two fields for it, allowed by the owner (`customerName`, `customerEmail`, additive:
CONTRACT-DTOS).

- `lib/types/order.ts`: the two fields.
- `app/admin/orders/[orderNumber]/page.tsx`: a Customer card (name, email as a mail link, account or guest); the heading shows
  the name instead of the account number.
- `components/admin/OrdersTable.tsx`: each row's Shipping cell has the next step (dispatched, in transit, delivered), one step
  at a time as the API allows, without opening the order. Guest orders say "Guest" instead of an empty "Customer #".
- `app/admin/admin.css`: the admin's reset (`.admin button`) outranked `.btn-outline`, so every outline button was drawn
  without its border; it now keeps it.

## Tenth amendment, 1 December 2026

The owner chose to launch Adventure before the production sprint, and added its storefront to this repository as
`second-frontend/`. It is not frozen: its look is being rebuilt with its brand, so CI builds, type-checks, audits and lints it
(`adventure-storefront`) but does not compare it with a baseline. Matessa's freeze is unchanged.

- First commit: the storefront exactly as the owner gave it.
- Then the same API fixes Matessa received (third amendment and later): shared catalog reads on the server, cleared after a
  catalog write; a missing product is a 404 page, a busy shop is not; sign-in retries while the app starts; coupon check
  without a token; order lookup by number; the order's customer fields.
- `lib/server/catalog.ts` no longer falls back to the design's sample helmets when the shop is empty or unreachable: a
  shopper could not buy them.
- The local stack builds Adventure's own image (port 3000) instead of borrowing Matessa's, and the checks call its storefront.

## Eleventh amendment, 5 December 2026

The owner replaced the culture section's video with a lighter encode of the same film (5.9 MB to 3.5 MB), so the page loads
faster on phones.

- `public/wim/culture.mp4`: the lighter file. No code change.

## Twelfth amendment, 5 December 2026

The owner had every admin page checked with real data while the Adventure console was built from this one, and asked for the
sidebar's pattern and label to be fixed. What the check found, and the sidebar:

- `components/admin/RevealCharts.tsx`, `components/admin/AdminShell.tsx`, `app/admin/page.tsx`: charts drew only on the
  dashboard, so the customers page's ring stayed hidden. The reveal now lives in the admin shell and also serves charts that
  arrive later (another page, a tab, a filter).
- `components/admin/Topbar.tsx`: the contacts page was titled "Dashboard"; it is "Contacts".
- `app/admin/admin.css`: a wide table made the page wider than a phone; it now scrolls inside its card. The sidebar's pattern
  is the brand's leaf lines in cream (`public/brand/leaf-lines-cream.webp`, cut from the brand pattern, 85 KB instead of
  265 KB) instead of a pale block, and "Console" sits under the name in Matessa orange, also in the phone menu.
- `app/admin/layout.tsx`: the console has its own tab title and is not indexed.

## Thirteenth amendment, 5 December 2026

The owner asked that nothing of the page shows until it has loaded, behind an animated logo, with the full green screen only
when entering the site.

- `components/layout/SiteLoader.tsx`, `components/layout/site-loader.css`, `app/layout.tsx`: the first page of a visit opens
  on the green field where the gourd fills with mate, until the page, the fonts and the home hero are ready (at least one
  pour, 8 s at most), then lifts away. A later full load shows only the gourd on the page's cream. Server-rendered with a
  small inline script (the CSP already allows inline scripts), so it is there in the first paint; hidden without JavaScript,
  a CSS failsafe after 9 s, still under reduced motion.
- `components/layout/RouteLoader.tsx`, `app/loading.tsx`, `app/admin/loading.tsx`: moving between pages shows the same gourd
  while the next page waits for data; a page ready at once shows nothing.
- `components/home/HeroFlavorCycler.tsx`: the hero holds the loader (`data-loader-hold`) until its 3D pouch is drawn or the
  flat pouch is chosen.

## Fourteenth amendment, 6 December 2026

The owner asked for products to be deactivated and reactivated from both consoles, for the catalogue to be filtered, for
prices to be labelled in rupees, and for uploaded photos to show when the storefront runs in a container.

- `components/admin/ProductEditor.tsx`, `lib/server/adminCatalog.ts`: a product can be deactivated and reactivated from its
  editor; inactive products stay in the console's list.
- `app/admin/catalog/page.tsx`, `components/admin/CatalogView.tsx`: the catalogue is filtered by status and category.
- `components/admin/ProductModal.tsx`, `components/admin/DiscountModal.tsx`: prices and fixed discounts are labelled in rupees.
- `app/media/[...path]/route.ts`, `next.config.ts`, `middleware.ts`: uploaded images (`/media/*`) are passed to the backend
  by a route that reads the backend's address at run time. The rewrite it replaces was fixed when the image was built, so in
  a container every picture showed only its name. The middleware leaves `/media/*` alone.

## Fifteenth amendment, 6 December 2026

The owner had both storefronts audited and asked for the findings to be fixed. In this one:

- `app/not-found.tsx`: an unknown address shows the storefront's own 404 page instead of Next's default.
- `app/robots.ts`, `app/sitemap.ts`, `lib/server/siteUrl.ts`: `robots.txt` and `sitemap.xml`, with the site's address from
  `SITE_URL` or the request; the console, account, cart and checkout are not indexed.
- `components/checkout/CheckoutView.tsx`: an applied coupon is checked again when the subtotal changes, and the order cannot
  be placed until that check has answered, so the discount shown is the one the order gets.
- `app/api/bff/[...path]/route.ts`: when the backend cannot be reached, the browser gets a JSON 503 ("briefly unavailable")
  instead of an unhandled error.

## Sixteenth amendment, 7 December 2026

The owner found the order-confirmed page bare: a slim footer under a short message. They asked for the full footer and the
order's details on it.

- `app/order-confirmed/page.tsx`: the full footer, as on the cart.
- `components/checkout/CheckoutView.tsx`, `components/checkout/OrderConfirmed.tsx`: the checkout leaves the customer's name,
  email and phone, the shipping address, the lines and the money in this tab's storage, and the confirmation shows them in
  cards (customer, shipping to, the order). Opened without them, it still shows only the order number.

## Seventeenth amendment, 7 December 2026

The owner asked for a calmer, tighter home page.

- `components/home/HeroFlavorCycler.tsx`: each blend stays five seconds, then the next, in a loop. Hovering no longer stops
  it; it still waits while the visitor reads the pouch's back or an ingredient, and touching the pouch starts the blend's
  five seconds again.
- `app/matessa.css`, `public/brand/hero-leaf-mask.webp`: the brand's leaf lines lie over the hero's colour field, faint
  (15%), drifting slowly, and in the shown blend's colour, so they change with it. The mask is the footer pattern with its
  logo mark taken out.
- `components/layout/SiteHeader.tsx`, `components/layout/HeaderAfterHero.tsx`, `app/page.tsx`: on the home page the solid
  header slides in once the hero has scrolled away and out again when it comes back. One session read serves both headers.
- `components/home/WhyDrinkMate.tsx`, `components/home/BlendCards.tsx`, `components/home/EnergyComparison.tsx`: "Why Drink
  Mate?" pins only its panel, centred under the header, instead of a full-window box, for the same length of scrolling.
  The gaps from "Our Blends" to it and from it to "Better Than Tea" fall from about 375 and 200 pixels to about 130.

## Eighteenth amendment, 7 December 2026

The owner asked that a guest can cancel an order from the tracking page, as an account holder can from theirs, and that
the page then says what happens to the money. The backend gained `POST /api/orders/track/cancel` (contract: 92 endpoints),
which takes the same proof as tracking, the order number and the email it was placed with.

- `lib/api/endpoints/orders.ts`: `cancelTracked(number, email)` calls it, without a token.
- `components/orders/TrackView.tsx`: a found order that has not shipped has a "Cancel order" button, after a confirm. Once
  cancelled, the page shows `CancelledNotice`.
- `components/orders/CancelledNotice.tsx`: "Your order has been cancelled."; if it was paid online, also that the money is
  refunded to the way it was paid within 5–7 business days. Cash on delivery gets the first sentence only.
- `app/orders/[orderNumber]/page.tsx`, `components/orders/CancelOrderButton.tsx`: the signed-in shopper's order page had no
  way to cancel; it now has the same button until the order ships, and the same notice after.
- Tracking (and so the guest cancel) also finds an order placed from an account, with that account's email: the owner
  tracked their own account orders and got "No order found".

## Nineteenth amendment, 8 December 2026

The owner asked for a few account and page fixes.

- `components/auth/AuthForm.tsx`: a customer who signs in or signs up lands on the home page, not the account page. Staff
  still go to the console, and `?next` still wins.
- `components/layout/SiteHeader.tsx`: signed in, the account button shows the email's Gravatar photo, or the email's first
  letter when there is none (Gravatar answers a transparent image, `d=blank`, so the letter shows through).
- `components/layout/SiteFooter.tsx`, `app/matessa.css`: a page with the slim footer that is shorter than the window fills
  it, so no strip of page colour shows under the footer (seen on My Orders).

## Twentieth amendment, 8 December 2026

The owner's last edits before launch.

- `components/layout/SiteFooter.tsx`: on phones the Contact Us column is centred under the two link columns instead of
  sitting at the left. Customer Service gains "My Orders" (`/orders`). The location reads "Rajasthan, India". The bottom
  bar keeps only "© 2027 Matessa" and the social links ("matessa.in" is removed). On desktop the line under the logo is
  centred on it.
- `components/what-is-mate/StackGallery.tsx`: the card shown first (on top of the stack) is `matee5`.
- `components/what-is-mate/WhatIsMateSections.tsx`: the timeline's last step, Modern Fusion, is 2027.
- `public/brand/story-branding.webp`: the owner's new picture for "The Birth of Matessa" on Our Story.
- `app/product/[slug]/page.tsx`, `components/product/CultureBand.tsx`: the culture band ("Good Things Are Growing In The
  Shade", with `culture.mp4`) shows under every product's description, not only on three slugs that the live catalogue
  does not use. Its text is unchanged; the card gains a thin gold hairline, a soft shadow and a short gold rule above the
  heading, the text is centred beside the video, and the video fades into the green on its inner edge.
- `app/product/[slug]/page.tsx`: until a product has a review, its page shows no stars, no "No reviews yet" and no
  "Customers Reviews" testimonials. A customer who has received it can still write the first one.
- `components/product/ProductCard.tsx`: the card no longer shows the category above the name (shop, search, wishlist).

## Twenty-first amendment, 8 December 2026

More of the owner's edits before launch.

- `app/page.tsx`, `components/home/BlendCards.tsx`, `lib/utils/blend.ts`: Our Blends lists only the products of the
  category named "Mate" (none when it is missing), in the order Masala, Lemon & Ginger, Raw. The blend is told by its slug
  or name ("raw", or "row" as the catalogue spells it), and its card always shows the brand's pouch photo, not the
  product's own pictures, which the shop and the product page still show. The pattern behind Masala is orange, behind
  Lemon yellow; Raw keeps the cream one.
- `components/product/ProductCard.tsx`, `app/admin/admin.css`: product pictures in the shop and in the console's catalogue
  show whole, at their own proportions, instead of cropped to fill the square.
- `components/product/ProductBuyPanel.tsx`: on phones Buy Now comes first, then Add to Cart, then the quantity. Desktop is
  unchanged.
- `components/admin/DescriptionEditor.tsx`, `components/admin/ProductModal.tsx`, `app/admin/admin.css`: the product
  description is edited in a box that grows with the text, with buttons for bold, italic, struck-through and bullet lines,
  and a character count against the 4000 limit.
- `lib/utils/richText.ts`, `components/ui/RichText.tsx`, `app/product/[slug]/page.tsx`: the product page draws those
  marks (`**bold**`, `*italic*`, `~~struck~~`, lines starting "- ", a blank line between paragraphs) as React elements,
  never as HTML. A description without marks reads as before. The API still stores plain text.
- `components/product/CustomerReviews.tsx`, `app/page.tsx`, `app/product/[slug]/page.tsx`: the three customer
  testimonials (with the photos in `public/brand`) are restyled and shown on the home page before the footer and on every
  product page under the culture band. This replaces the twentieth amendment's rule that they wait for a first review;
  the stars and the review list still do.
- `components/admin/ProductEditor.tsx`, `app/admin/admin.css`: on phones the console's product page no longer runs off
  the right edge; its buttons (Catalog, Edit product, Deactivate) wrap under the title and share the width.
- `app/about/page.tsx`: "The Birth of Matessa" on Our Story shows the owner's new picture, `public/brand/story-brand.webp`,
  which replaces `story-branding.webp` (removed).
- `components/home/BlendCards.tsx`: on phones a blend's name is smaller, so "Matessa Lemon & Ginger" fits on one line,
  and the card's content (the Explore Blend button included) sits 16px from its sides and top, with 24px under
  the button so it does not sit on the card's edge.
- `components/product/CultureBand.tsx`: the gold hairline around the card and the short gold rule above the heading,
  added in the twentieth amendment, are removed.
- `components/layout/SiteFooter.tsx`: the Quick Links column is removed (the header has the same links). Desktop: the
  logo at the left, Customer Service in the middle, Contact at the right. Phones: the logo centred on top, then
  Customer Service and Contact Us side by side, their titles and the contact lines a little smaller to fit.
- `components/product/ProductCard.tsx`: the product name on the card is a size smaller.
- `components/home/BlendCards.tsx`: Masala's line reads "Cinnamon · Cardamom", two ingredients like the other blends.

## Twenty-second amendment, 9 December 2026

A variant may have its own description (ADR-0022).

- `lib/types/catalog.ts`, `lib/server/product.ts`: the variant request and answer carry `description`.
- `components/admin/VariantModal.tsx`: a variation's form has the description editor (bold, italic, struck through,
  bullets). The product's own stock (the default variant) has none: its product's description is the one shown. The
  form always sends the field, since a save without it clears it.
- `components/product/ProductBuyPanel.tsx`, `app/product/[slug]/page.tsx`: the description under the buy panel is the
  chosen size's own, or the product's when the size has none; it changes as the shopper picks another size.

## Twenty-third amendment, 10 December 2026

A product may sit in a subcategory, and the storefront says so (ADR-0023). Until now the console offered the top
level only, because `GET /api/categories` lists nothing below it.

- `lib/server/adminCatalog.ts`, `components/admin/ProductModal.tsx`: the product form offers every category, written
  "Parent › Child"; the catalogue and the product's page name a subcategory instead of showing "—".
- `lib/server/promotions.ts`: a discount may target a subcategory.
- `lib/server/catalog.ts`, `app/page.tsx`, `lib/api/endpoints/products.ts`: a shop tab, its count and Our Blends on the
  home page include the products of the category's subcategories (`includeSubcategories=true`).
- `lib/server/catalog.ts`, `lib/server/product.ts`, `lib/server/wishlist.ts`, `lib/utils/categoryTree.ts` (new): a product
  in a subcategory is shown with that subcategory's name.

## Twenty-fourth amendment, 15 December 2026

The owner replaces the newsletter popup with the offer in the scrolling bar (#260).

- `components/newsletter/NewsletterPopup.tsx` (removed), `app/layout.tsx`: no popup asks for an email any more. Removed files of
  the baseline are listed in `.github/storefront-removed.txt`; CI checks that they stay away.
- `components/home/CurvedMarquee.tsx`: the curved bar after the hero also says, twice a round, "Use code MATE15 · Enjoy 15% off", the code
  and the offer in yellow. Screen readers get the offer once. The code works when the owner has made that coupon.

## Twenty-fifth amendment, 15 December 2026

Two checks look at the final form of an address, not only at what was typed (#261).

- `lib/utils/safeNext.ts`: a destination after sign-in that turns into another site once it is tidied up is refused.
- `lib/server/guard.ts`: a path part with `%`, `?` or `#` left after decoding is refused, so it cannot become another path.
- `scripts/ci/storefront-guards.test.mjs` proves both for both stores, in CI.

## Twenty-sixth amendment, 15 December 2026

A refused coupon says why (#263).

- `components/checkout/CheckoutView.tsx`: when the server refuses the coupon of an order, the page says why and removes
  it, instead of "something in your basket just changed".
- `lib/types/contact.ts`: a comment, as a newsletter sign-up gives no code any more.

## Twenty-seventh amendment, 15 December 2026

A shared device keeps nothing of the last shopper (#264).

- `lib/session/signOut.ts` (new): signing out also clears what the checkout kept in the tab, and tells the page when it failed.
- `components/account/AccountView.tsx`, `components/admin/Sidebar.tsx`: a failed sign-out stays on the page, says so and can be tried again.
- `components/checkout/CheckoutView.tsx`: a saved form that another account typed is not filled in.
- `lib/types/order.ts`: a comment, as tracking without an account no longer answers the address.
- `scripts/ci/storefront-sign-out.test.mjs` proves the first and third for both stores, in CI.

## Twenty-eighth amendment, 15 December 2026

A new password ends every session at once, also the one that set it (#265).

- `lib/session/signInAgain.ts` (new), `components/account/AccountView.tsx`, `components/admin/AccountView.tsx`: after a
  password change the page signs in with the new password, so the shopper or manager stays where they are. When that
  fails, the page asks them to sign in.

## Twenty-ninth amendment, 15 December 2026

One visitor can make the storefront do only so much (#266).

- `lib/server/limits.ts` (new): the shape of a refresh token, and how large a request may be: 256 KB, or 10 MB for a
  signed-in picture upload, four at a time.
- `app/api/bff/[...path]/route.ts`, `app/api/session/login/route.ts`, `app/api/session/register/route.ts`: read a body up
  to that size only.
- `lib/session/cookies.ts`, `middleware.ts`: a made-up refresh cookie is not sent to the backend, a refresh carries the
  visitor's address, and a busy backend no longer signs anybody out.
- `lib/api/endpoints/products.ts`, `app/shop/page.tsx`: the shared cache keeps the first 20 pages of a list, and the shop
  page accepts only the store's own categories.

## Thirtieth amendment, 16 December 2026

Small fixes the owner asked for (#284).

- `components/shop/ShopTabs.tsx`: choosing a category keeps the place on the page.
- `components/layout/SiteHeader.tsx`: the logo is 15% smaller, and the cream one stands exactly in the middle.
- `components/layout/HeaderAfterHero.tsx`, `app/matessa.css`: on a phone the home page's header fades in at its
  full size after the hero, stays whole while scrolling, and fades into the hero's own header at the top.
- `app/layout.tsx`, `app/globals.css`, `components/cart/CartDrawer.tsx`: nothing makes the page wider than a phone's
  screen, so the header keeps its size and the logo stays in the middle. The closed cart and menu cast no shadow on
  the edges of the page, and no part of the closed cart shows there.
- `components/layout/SiteFooter.tsx`: no thin line between the footer's curve and the band under it.
- `components/product/ProductCard.tsx`, `app/shop/page.tsx`, `app/search/page.tsx`, `app/wishlist/page.tsx`: a square
  white tile with a dark green outline and the whole photo, with the name and the price under it.
- `components/home/CurvedMarquee.tsx`: the offer is orange, the phrases have more room, "hand-blended in small batches" is gone and it moves a bit faster.
- `components/checkout/OrderConfirmed.tsx`: "Order number" before the number, and the customer's name instead of the email.
- `components/ui/PasswordInput.tsx`, `components/ui/password-input.css` (new): an eye on the right of a password field shows
  or hides it. Used by `components/account/AccountView.tsx`, `components/admin/AccountView.tsx`,
  `components/admin/ProvisionModal.tsx`, `components/auth/AuthForm.tsx` and `components/auth/ForcePasswordChange.tsx`.
- `app/product/[slug]/page.tsx`: the "Shop / product" line above the product is gone.
- `components/media/useSwipeTrack.ts` (new), `components/product/ProductGallery.tsx`,
  `components/what-is-mate/WhatIsMateSections.tsx`: on a phone the product photos and the "How To Prepare" steps are
  swiped. The photos show a "1 / 4" counter there instead of the small pictures, and each step plays its own video.
- `components/home/BlendCards.tsx`: the row of blends moves sideways only, so the first downward swipe on a phone scrolls
  the page.
- `components/home/domeMotion.ts` (new), `components/home/DomeGallery.tsx`, `app/matessa.css`,
  `public/brand/gal-*-tile.webp` (new): "Who Drinks Mate?" follows the finger closely and glides. A quick swipe, or one
  past the dome's top or bottom edge, scrolls the page. The photos on the dome are small and already grey.

## Thirty-first amendment, 18 December 2026

The release builds and scans the storefront's image (#281).

- `Dockerfile`: the image that runs the storefront keeps only Node. npm, yarn and corepack, which came with the base
  image and carried fixable high and critical findings, are removed, and Alpine's packages are upgraded. The
  storefront's code does not change.

## Thirty-second amendment, 20 December 2026

Small fixes the owner asked for after launch (#293).

- `components/ui/useSwipeToClose.ts` (new), `components/layout/MobileDrawer.tsx`, `components/cart/CartDrawer.tsx`: on a
  phone the menu and the cart follow the finger and close with a swipe back the way they came. A short or slow pull
  springs back, and an up-and-down move still scrolls the panel.
- `components/home/WhyDrinkMate.tsx`: each reason has its own point on a shorter scroll; a reason shows once its point
  is reached, never before, and a scroll that stops between two points glides to the nearer one.
- `components/home/BlendCards.tsx`: the Lemon & Ginger label reads "Lemon Peel · Ginger".
- `components/layout/NavLinks.tsx`, `components/home/HealthFocus.tsx`: "What is mate?" and "Don't know Mate?", without the "!".
- `components/media/LazyVideo.tsx`, `components/what-is-mate/WhatIsMateSections.tsx`: the "How To Prepare" videos
  download one after another, step 1 first: the next starts only once the one before can show its first frame, so a
  later step never appears before an earlier one.

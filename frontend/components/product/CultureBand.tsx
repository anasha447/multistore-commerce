import { LazyVideo } from "@/components/media/LazyVideo";

/** PDP culture band (design: Product Page.dc.html §Culture), shown under every product's description: a dark-green
 *  card with the matessa-pattern texture, yellow Asul heading + copy, and a looping culture video. The card has a
 *  thin gold hairline and a soft shadow; the text sits centred beside the video, under a short gold rule; the video
 *  melts into the green on its inner edge (top on phones, left on desktop) instead of meeting it in a hard line. */
export function CultureBand() {
  return (
    <section className="mx-auto max-w-[1200px] px-5 py-12 nav:px-8 nav:py-16">
      <div className="relative overflow-hidden rounded-[2rem] bg-darkgreen shadow-[0_40px_80px_-40px_rgba(31,45,25,0.6)] ring-1 ring-inset ring-yellow/20">
        <div
          aria-hidden="true"
          className="absolute inset-0 opacity-15"
          style={{
            backgroundImage: "url('/brand/matessa-pattern.webp')",
            backgroundSize: "360px",
            mixBlendMode: "screen",
          }}
        />
        {/* video is flush to the card edges — padding lives on the text column only */}
        <div className="relative flex flex-col-reverse items-stretch nav:flex-row">
          <div className="flex flex-1 flex-col justify-center p-8 nav:p-14 nav:pr-10">
            <span aria-hidden="true" className="mb-6 block h-[3px] w-14 rounded-full bg-yellow" />
            <h2 className="font-heading font-bold text-yellow [font-size:clamp(30px,3.6vw,50px)] leading-[1.14] [text-wrap:balance]">
              Good Things Are Growing In The Shade
            </h2>
            <p className="mt-5 max-w-[48ch] font-body text-[15px] font-medium leading-[1.8] text-craemy/90 nav:text-[17px]">
              Long before energy drinks, there was mate. For centuries this has been the daily natural fuel of South
              America, yet it remains a secret here in Asia. Be among the first to discover the forest&apos;s ancient
              answer to lasting energy and focus.
            </p>
          </div>
          <div className="relative w-full flex-1">
            <LazyVideo
              src="/wim/culture.mp4"
              aria-label="Yerba mate growing in the shade"
              className="block h-full min-h-[300px] w-full object-cover nav:min-h-[480px]"
            />
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0 bg-gradient-to-t from-darkgreen via-darkgreen/0 via-30% to-transparent nav:bg-gradient-to-r nav:via-25%"
            />
          </div>
        </div>
      </div>
    </section>
  );
}

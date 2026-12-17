"use client";

// PDP gallery (design: Product Page.dc.html) — main square image, swiped on a phone with a "1 / 4" counter on it;
// on a computer a thumbnail rail below chooses the photo.
import Image from "next/image";
import { SWIPE_SLIDE, SWIPE_TRACK, useSwipeTrack } from "@/components/media/useSwipeTrack";
import { mediaUrl } from "@/lib/utils/media";
import type { ProductImageView } from "@/lib/server/product";

export function ProductGallery({ images, name }: { images: ProductImageView[]; name: string }) {
  const { ref, active: i, onScroll, go } = useSwipeTrack();
  const list = images.length > 0 ? images : [{ url: "/brand/leaf-pattern-light.webp", alt: name }];

  return (
    <div>
      <div className="relative overflow-hidden rounded-[2rem] bg-gray-100">
        <div ref={ref} onScroll={onScroll} role="group" aria-label="Product photos" className={SWIPE_TRACK}>
          {list.map((img, idx) => (
            <div key={img.url + idx} className={`${SWIPE_SLIDE} bg-gray-100`}>
              <Image
                src={mediaUrl(img.url)}
                alt={img.alt || name}
                width={720}
                height={720}
                priority={idx === 0}
                className="aspect-square w-full object-contain mix-blend-multiply"
              />
            </div>
          ))}
        </div>
        {list.length > 1 && (
          <p className="pointer-events-none absolute bottom-4 right-4 rounded-full bg-darkgreen/80 px-3 py-1 font-body text-sm font-bold tabular-nums text-white nav:hidden">
            <span className="sr-only">Photo </span>
            {i + 1} / {list.length}
          </p>
        )}
      </div>
      {list.length > 1 && (
        <div className="mt-3 hidden gap-3 nav:flex">
          {list.map((img, idx) => (
            <button
              key={img.url + idx}
              type="button"
              aria-label={`Photo ${idx + 1}`}
              aria-current={idx === i}
              onClick={() => go(idx, false)}
              className={`overflow-hidden rounded-2xl border-2 bg-gray-100 transition-colors ${
                idx === i ? "border-orange" : "border-transparent hover:border-gray-300"
              }`}
            >
              <Image
                src={mediaUrl(img.url)}
                alt=""
                width={96}
                height={96}
                className="aspect-square w-20 object-contain mix-blend-multiply"
              />
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

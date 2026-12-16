/* eslint-disable @next/next/no-img-element */
"use client";

// The product's photos in the gear tiles' frame: a thin outline cut away at the bottom-right, where the counter
// sits (01 / 04). The photo fills the frame (3:4); the brand's contour lines show only where there is no photo yet.
// On a phone the photos swipe sideways; on a computer they crossfade in the frame and thumbnails sit below it.
import { useEffect, useRef, useState } from "react";
import type { ProductImageView } from "@/lib/server/product";

const pad = (n: number) => String(n).padStart(2, "0");

export function ProductGallery({ images, placeholder = false }: { images: ProductImageView[]; placeholder?: boolean }) {
  const trackRef = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState(0);
  const many = images.length > 1;

  // swiping (phones) moves the counter; on a computer the track does not scroll, so this stays quiet
  useEffect(() => {
    const track = trackRef.current;
    if (!track) return;
    const onScroll = () => {
      if (track.scrollWidth > track.clientWidth && track.clientWidth > 0) {
        setActive(Math.round(track.scrollLeft / track.clientWidth));
      }
    };
    track.addEventListener("scroll", onScroll, { passive: true });
    return () => track.removeEventListener("scroll", onScroll);
  }, []);

  const show = (i: number) => {
    setActive(i);
    const track = trackRef.current;
    if (track && track.scrollWidth > track.clientWidth) {
      track.scrollTo({ left: i * track.clientWidth, behavior: "smooth" });
    }
  };

  return (
    <section className={`pg${placeholder ? " is-placeholder" : ""}`} aria-label="Product photos">
      <div className="pg-frame">
        <div className="pg-media">
          <span className="pg-pattern" aria-hidden="true" />
          <div className="pg-track" ref={trackRef}>
            {images.map((img, i) => (
              <div className={`pg-slide${i === active ? " is-active" : ""}`} key={img.url + i} aria-hidden={i !== active}>
                <img src={img.url} alt={img.alt} loading={i === 0 ? "eager" : "lazy"} fetchPriority={i === 0 ? "high" : undefined} decoding="async" />
              </div>
            ))}
          </div>
        </div>
        {many && (
          <div className="pg-corner" aria-live="polite">
            <b>{pad(active + 1)}</b> / {pad(images.length)}
          </div>
        )}
      </div>

      {many && (
        <div className="pg-thumbs" role="group" aria-label="Choose a photo">
          {images.map((img, i) => (
            <button
              key={img.url + i}
              type="button"
              className={`pg-thumb${i === active ? " is-active" : ""}`}
              aria-label={`Photo ${i + 1} of ${images.length}`}
              aria-pressed={i === active}
              onClick={() => show(i)}
            >
              <img src={img.url} alt="" loading="lazy" decoding="async" />
            </button>
          ))}
        </div>
      )}
    </section>
  );
}

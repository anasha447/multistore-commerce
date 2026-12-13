"use client";

// The Size guide button and its chart (issue #253): one image per subcategory, opened over the page. A native
// <dialog> so Escape, the focus trap and the back layer come from the browser; a click outside the image closes it.

import { useRef } from "react";

export function SizeGuide({ src, productName }: { src: string; productName: string }) {
  const ref = useRef<HTMLDialogElement>(null);

  return (
    <>
      <button type="button" className="pdp-size-guide" onClick={() => ref.current?.showModal()}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M3 8h18v8H3z" />
          <path d="M7 8v3M11 8v4M15 8v3M19 8v4" />
        </svg>
        Size guide
      </button>
      <dialog
        ref={ref}
        className="pdp-guide"
        aria-label={`Size guide for ${productName}`}
        onClick={(e) => {
          if (e.target === e.currentTarget) e.currentTarget.close();
        }}
      >
        <div className="pdp-guide-card">
          <div className="pdp-guide-head">
            <h2>Size guide</h2>
            <button type="button" className="pdp-guide-close" onClick={() => ref.current?.close()} aria-label="Close the size guide">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
                <path d="M6 6l12 12M18 6L6 18" />
              </svg>
            </button>
          </div>
          {/* eslint-disable-next-line @next/next/no-img-element -- a chart from public/, shown at its own size */}
          <img src={src} alt={`Size chart for ${productName}`} loading="lazy" decoding="async" />
          <p>Between two sizes? Write to us with your measurement and we&apos;ll help you choose.</p>
        </div>
      </dialog>
    </>
  );
}

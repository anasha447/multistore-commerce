/* eslint-disable @next/next/no-img-element */
// A category with nothing on its shelf yet: it still shows, as a teaser, in the store's own name for it.
export function ComingSoon({ name }: { name: string }) {
  return (
    <div className="gsoon">
      <img className="gsoon-mark" src="/logo/logo.webp" alt="" aria-hidden="true" />
      <p className="gsoon-meta">{name}</p>
      <h3 className="gsoon-title">
        Coming <em>soon.</em>
      </h3>
      <p className="gsoon-line">We&apos;re still testing these. They land here first.</p>
    </div>
  );
}

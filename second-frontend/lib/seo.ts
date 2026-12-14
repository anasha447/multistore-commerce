// Share-preview defaults. A page that sets its own openGraph replaces the root's whole object (Next merges metadata
// one level deep), so pages spread these in.
export const SHARE_DEFAULTS = {
  type: "website" as const,
  siteName: "Adventure Dose",
  locale: "en_IN",
};

export const DEFAULT_SHARE_IMAGE = {
  url: "/about/on-road.webp",
  width: 1248,
  height: 832,
  alt: "A rider in the Adventure Dose helmet on a forest road at golden hour",
};

/**
 * A public page's title, description and canonical address, its share preview included (otherwise the root's
 * description shows). The address is relative: the root layout's metadataBase makes it absolute.
 */
export function pageMetadata(title: string, description: string, path: string) {
  return {
    title,
    description,
    alternates: { canonical: path },
    openGraph: { ...SHARE_DEFAULTS, title: `${title} — Adventure Dose`, description, url: path, images: [DEFAULT_SHARE_IMAGE] },
  };
}

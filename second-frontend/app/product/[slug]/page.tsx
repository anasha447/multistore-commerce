import Link from "next/link";
import { notFound } from "next/navigation";
import { TopBar } from "@/components/layout/TopBar";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { ProductGallery } from "@/components/product/ProductGallery";
import { ProductInfo } from "@/components/product/ProductInfo";
import { ProductBuyPanel } from "@/components/product/ProductBuyPanel";
import { MoreRail } from "@/components/product/MoreRail";
import { getProductDetailBySlug, type ProductDetail } from "@/lib/server/product";
import { getGearPage, type GearTileData } from "@/lib/server/catalog";
import { DEFAULT_SHARE_IMAGE, SHARE_DEFAULTS } from "@/lib/seo";
import "@/components/gear/gear.css";
import "@/components/product/pdp.css";
import { VariantChoiceProvider, VariantStory } from "@/components/product/VariantChoice";
import { firstChoice } from "@/lib/utils/variantChoice";
import { plainText } from "@/lib/utils/richText";
import { ProductFaq } from "@/components/product/ProductFaq";
import { sizeGuideFor } from "@/lib/server/sizeGuide";
import { siteUrl } from "@/lib/server/siteUrl";
import { JsonLd } from "@/components/JsonLd";

// The product page, in the dark world: the framed gallery, then who it is, its price and sizes, the buttons, the
// story from the catalog, and more from the same category. Nothing about the product is written here.
export const dynamic = "force-dynamic";

/** How many products "More from" the category scrolls through. */
const RELATED = 12;

export async function generateMetadata({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = await params;
  const product = await getProductDetailBySlug(slug).catch(() => null);
  if (!product) return { title: "Gear" };
  const description = ((product.description && plainText(product.description)) || `${product.name}, from Adventure Dose's ${product.categoryName}.`).slice(0, 160);
  const photo = product.placeholder ? undefined : product.images[0];
  return {
    title: product.name,
    description,
    alternates: { canonical: `/product/${product.slug}` },
    openGraph: {
      ...SHARE_DEFAULTS,
      title: product.name,
      description,
      url: `/product/${product.slug}`,
      images: [photo ? { url: photo.url, alt: photo.alt } : DEFAULT_SHARE_IMAGE],
    },
  };
}

function Assurance() {
  return (
    <ul className="pdp-assure">
      <li>
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M3 7h11v9H3zM14 10h4l3 3v3h-7" />
          <circle cx="7" cy="17.5" r="1.6" />
          <circle cx="17.5" cy="17.5" r="1.6" />
        </svg>
        Free shipping
      </li>
    </ul>
  );
}

function MoreFrom({ product, tiles }: { product: ProductDetail; tiles: GearTileData[] }) {
  if (tiles.length === 0) return null;
  return (
    <section className="pdp-more" aria-labelledby="pdp-more-title">
      <div className="pdp-more-head">
        <h2 id="pdp-more-title" className="pdp-more-title">
          More from <em>{product.categoryName}</em>
        </h2>
        <Link className="cg-all" href={`/shop?category=${product.categoryId}`}>
          See all <span aria-hidden="true">→</span>
        </Link>
      </div>
      <MoreRail tiles={tiles} label={`More from ${product.categoryName}`} />
    </section>
  );
}

export default async function ProductPage({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = await params;
  const product = await getProductDetailBySlug(slug);
  if (!product) notFound();

  const related = await getGearPage({ categoryId: product.categoryId, size: RELATED + 1 }); // one more: the product itself may be among them
  const more = related.items.filter((t) => t.id !== product.id).slice(0, RELATED);
  const basePrice = product.price;
  const sizeGuide = sizeGuideFor(product.categorySlug);
  const base = await siteUrl();
  const at = (path: string) => new URL(path, base).toString();
  const buyable = product.variants.filter((v) => !v.defaultVariant || product.variants.length === 1);
  const structured = {
    "@context": "https://schema.org",
    "@type": "Product",
    name: product.name,
    description: (product.description && plainText(product.description)) || undefined,
    sku: product.sku || undefined,
    brand: { "@type": "Brand", name: "Adventure Dose" },
    category: product.categoryName,
    image: product.placeholder ? undefined : product.images.map((i) => at(i.url)),
    offers: {
      "@type": "Offer",
      url: at(`/product/${product.slug}`),
      priceCurrency: "INR",
      price: product.price.toFixed(2),
      availability: buyable.some((v) => v.available) ? "https://schema.org/InStock" : "https://schema.org/OutOfStock",
    },
  };

  return (
    <VariantChoiceProvider initial={firstChoice(product.variants)}>
      <JsonLd data={structured} />
      {/* Mobile (< lg): the gallery full width, the details below, Add to cart fixed at the bottom */}
      <div className="lg:hidden">
        <div className="shell pdp-page">
          <TopBar />
          <ProductGallery images={product.images} placeholder={product.placeholder} />
          <div className="pdp-body">
            <ProductInfo product={product} />
            <ProductBuyPanel variants={product.variants} basePrice={basePrice} sizeGuide={sizeGuide} productName={product.name} />
            <Assurance />
            <VariantStory productDescription={product.description} variants={product.variants} />
            <ProductFaq id="pdp-faq-m" />
          </div>
          <MoreFrom product={product} tiles={more} />
        </div>
      </div>

      {/* Desktop (≥ lg): the gallery on the left, the details beside it staying in view */}
      <div className="dk hidden lg:block pdp-page">
        <DesktopHeader />
        <div className="pdp-dk">
          <div className="pdp-dk-gallery">
            <ProductGallery images={product.images} placeholder={product.placeholder} />
          </div>
          <div className="pdp-dk-details">
            <ProductInfo product={product} />
            <ProductBuyPanel variants={product.variants} basePrice={basePrice} sticky={false} sizeGuide={sizeGuide} productName={product.name} />
            <Assurance />
            <VariantStory productDescription={product.description} variants={product.variants} />
          </div>
        </div>
        <ProductFaq id="pdp-faq-d" wide />
        <MoreFrom product={product} tiles={more} />
        <DesktopFooter />
      </div>
    </VariantChoiceProvider>
  );
}

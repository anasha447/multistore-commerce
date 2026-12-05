import Link from "next/link";
import type { ProductDetail } from "@/lib/server/product";
import { ShareButton } from "./ShareButton";

/** Who the product is: its category (a way back to the shelf), its name, and its reviews when it has any. */
export function ProductInfo({ product }: { product: ProductDetail }) {
  const { name, categoryId, categoryName, rating, reviewCount } = product;
  return (
    <section className="pdp-info">
      <div className="pdp-meta">
        <Link className="pdp-kicker" href={`/shop?category=${categoryId}`}>
          {`// ${categoryName}`}
        </Link>
        <ShareButton title={name} />
      </div>
      <h1 className="pdp-name">{name}</h1>
      {reviewCount > 0 && (
        <p className="pdp-rating">
          <span className="star" aria-hidden="true">
            ★
          </span>
          {rating != null && <b>{rating.toFixed(1)}</b>}
          <span>
            {reviewCount} review{reviewCount === 1 ? "" : "s"}
          </span>
        </p>
      )}
    </section>
  );
}

import type { ProductDetail } from "@/lib/server/product";
import { ShareButton } from "./ShareButton";

/** Who the product is: its name with the share button beside it, and its reviews when it has any. */
export function ProductInfo({ product }: { product: ProductDetail }) {
  const { name, rating, reviewCount } = product;
  return (
    <section className="pdp-info">
      <div className="pdp-meta">
        <h1 className="pdp-name">{name}</h1>
        <ShareButton title={name} />
      </div>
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

import Link from "next/link";
import Image from "next/image";
import type { ProductCardData } from "@/lib/types/product-card";
import { formatMoney } from "@/lib/utils/money";
import { mediaUrl } from "@/lib/utils/media";
import { BrandBadge } from "@/components/ui/brand";

export type { ProductCardData };

/** Product card: a square white tile with a dark green outline, and under it, on the page itself, the name in Asul and
 *  the price in green. The photo is shown whole, never cropped. Under the pointer only the outline changes, to orange.
 *  No category line: the shop's tabs already say which one. */
export function ProductCard({ product }: { product: ProductCardData }) {
  const { name, price, image, alt, href, badge } = product;
  return (
    <Link href={href} className="group block rounded-[22px] outline-none">
      <div className="relative overflow-hidden rounded-[22px] border-2 border-darkgreen bg-[#FFFFFF] transition-colors duration-300 group-hover:border-orange group-focus-visible:border-orange">
        {badge && (
          <div className="absolute right-3 top-3 z-10">
            <BrandBadge tone={badge.tone === "low" ? "orange" : "yellow"}>{badge.label}</BrandBadge>
          </div>
        )}
        <Image
          src={mediaUrl(image)}
          alt={alt}
          width={420}
          height={420}
          className="aspect-square w-full object-contain"
        />
      </div>
      <div className="px-1 pt-4">
        <h3 className="font-heading text-lg font-bold leading-snug text-darkgreen nav:text-xl">
          {name}
        </h3>
        <p className="mt-1 font-body text-base font-bold text-green nav:text-lg">{formatMoney(price)}</p>
      </div>
    </Link>
  );
}

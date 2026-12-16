import Link from "next/link";
import Image from "next/image";
import type { ProductCardData } from "@/lib/types/product-card";
import { formatMoney } from "@/lib/utils/money";
import { mediaUrl } from "@/lib/utils/media";
import { BrandBadge } from "@/components/ui/brand";

export type { ProductCardData };

/** Product card: a square tile in the brand's cream with a dark green outline, and under it, on the page itself, the
 *  name in Asul and the price in green. The photo is shown whole, never cropped, and multiplied onto the cream, so
 *  photos on white and cut-out photos look like one set. Under the pointer the outline turns orange and the leaf
 *  pattern of the home page's blend cards comes up. No category line: the shop's tabs already say which one. */
export function ProductCard({ product }: { product: ProductCardData }) {
  const { name, price, image, alt, href, badge } = product;
  return (
    <Link href={href} className="group block rounded-[22px] outline-none">
      <div className="relative isolate overflow-hidden rounded-[22px] border-2 border-darkgreen bg-[#F4EDD6] shadow-[0_4px_0_0_rgba(47,59,40,0.12)] transition-[border-color,box-shadow] duration-300 group-hover:border-orange group-hover:shadow-[0_6px_0_0_rgba(242,99,35,0.22)] group-focus-visible:border-orange group-focus-visible:ring-4 group-focus-visible:ring-orange/25">
        <span
          aria-hidden="true"
          className="absolute inset-0 bg-[url('/brand/leaf-pattern-light.webp')] bg-[length:260px] opacity-0 mix-blend-multiply transition-opacity duration-500 group-hover:opacity-70"
        />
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
          className="relative aspect-square w-full object-contain mix-blend-multiply"
        />
      </div>
      <div className="px-1 pt-4">
        <h3 className="font-heading text-lg font-bold leading-snug text-darkgreen decoration-orange decoration-2 underline-offset-4 group-hover:underline nav:text-xl">
          {name}
        </h3>
        <p className="mt-1 font-body text-base font-bold text-green nav:text-lg">{formatMoney(price)}</p>
      </div>
    </Link>
  );
}

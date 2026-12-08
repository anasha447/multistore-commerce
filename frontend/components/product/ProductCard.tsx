import Link from "next/link";
import Image from "next/image";
import type { ProductCardData } from "@/lib/types/product-card";
import { formatMoney } from "@/lib/utils/money";
import { mediaUrl } from "@/lib/utils/media";
import { BrandBadge } from "@/components/ui/brand";

export type { ProductCardData };

/** Product card (DESIGN-SYSTEM.md §5): white card, 2rem image tile with the photo
 *  shown whole at its own proportions (contained, never cropped), thin gray border → orange on hover, shadow lift +
 *  slight scale, Asul name, ₹ price in green. No category line: the shop's tabs already say which one. */
export function ProductCard({ product }: { product: ProductCardData }) {
  const { name, price, image, alt, href, badge } = product;
  return (
    <Link
      href={href}
      className="group block overflow-hidden rounded-[22px] border border-gray-300 bg-[#FFFFFF] shadow-lg transition-all duration-300 hover:-translate-y-1 hover:scale-[1.02] hover:border-orange hover:shadow-2xl"
    >
      <div className="relative bg-gray-100">
        {badge && (
          <div className="absolute left-3 top-3 z-10">
            <BrandBadge tone={badge.tone === "low" ? "orange" : "yellow"}>{badge.label}</BrandBadge>
          </div>
        )}
        <Image
          src={mediaUrl(image)}
          alt={alt}
          width={420}
          height={420}
          className="aspect-square w-full object-contain p-3 transition-transform duration-500 group-hover:scale-105"
        />
      </div>
      <div className="px-4 pb-4 pt-3.5">
        <h3 className="font-heading text-lg font-bold text-darkgreen">{name}</h3>
        <p className="mt-1 font-body text-lg font-bold text-green">{formatMoney(price)}</p>
      </div>
    </Link>
  );
}

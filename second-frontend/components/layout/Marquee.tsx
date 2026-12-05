import { Fragment } from "react";
import { perks, type MarqueeItem } from "@/lib/stubs/home";

interface MarqueeProps {
  items?: MarqueeItem[];
  label?: string;
}

function Item({ item }: { item: MarqueeItem }) {
  if (typeof item === "string") return <span>{item}</span>;
  return (
    <span className="marquee-deal">
      Use code <b>{item.code}</b> <em>Enjoy {item.offer}</em>
    </span>
  );
}

function PerkSet({ items, ariaHidden = false }: { items: MarqueeItem[]; ariaHidden?: boolean }) {
  return (
    <div className="marquee-set" aria-hidden={ariaHidden || undefined}>
      {items.map((item, i) => (
        <Fragment key={i}>
          <Item item={item} />
          <i>{"//"}</i>
        </Fragment>
      ))}
    </div>
  );
}

/** Drifting ticker (CSS-animated; duplicated set for a seamless loop): the brand's creed and the welcome coupon. */
export function Marquee({ items = perks, label = "Adventure Dose creed and welcome offer" }: MarqueeProps = {}) {
  return (
    <div className="marquee" aria-label={label}>
      <div className="marquee-track">
        <PerkSet items={items} />
        <PerkSet items={items} ariaHidden />
      </div>
    </div>
  );
}

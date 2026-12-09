/* eslint-disable @next/next/no-img-element */
// One product as a gear tile: a square frame with a thin outline, the product floating in it over the brand's
// contour lines, and the outline cut away at the bottom-right corner where the name sits (the shop adds the price).
// At rest the lines are grey and faint; under the pointer they warm to orange and drift. See gear.css.
import Link from "next/link";
import type { GearTileData } from "@/lib/server/catalog";
import { formatMoney } from "@/lib/utils/money";

export function GearTile({ tile, index, showPrice = false }: { tile: GearTileData; index: number; showPrice?: boolean }) {
  return (
    <li className={`gt${tile.soldOut ? " is-sold-out" : ""}${tile.placeholder ? " is-placeholder" : ""}`} style={{ ["--gt-i" as string]: index }}>
      <Link href={tile.href} className="gt-link">
        <div className="gt-frame">
          <div className="gt-media">
            <span className="gt-pattern" aria-hidden="true" />
            <img src={tile.image} alt={tile.alt} loading="lazy" decoding="async" />
          </div>
          {tile.soldOut && <span className="gt-flag">Sold out</span>}
          <div className="gt-label">
            <h3 className="gt-name">{tile.name}</h3>
            {showPrice && (
              <p className="gt-price">
                {formatMoney(tile.price)}
                {tile.listPrice !== null && (
                  <s>
                    <span className="sr-only">was </span>
                    {formatMoney(tile.listPrice)}
                  </s>
                )}
              </p>
            )}
          </div>
        </div>
      </Link>
    </li>
  );
}

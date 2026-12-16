/* eslint-disable @next/next/no-img-element */
// One product as a gear tile: a 3:4 frame with a thin outline, filled by the photo, and the outline cut away at the
// bottom-right corner where the name sits (the shop adds the price). Without a photo, the winged mark stands over the
// brand's contour lines: grey and faint at rest, orange and drifting under the pointer. See gear.css.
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

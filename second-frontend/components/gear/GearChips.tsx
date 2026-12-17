// The subcategories under the category tabs, as a quieter row of small tags. Each is a link: the choice is in the address.
import Link from "next/link";

export interface GearChip {
  key: string;
  name: string;
  count: number;
  href: string;
}

export function GearChips({ chips, active, label }: { chips: GearChip[]; active: string; label: string }) {
  return (
    <nav className="gchips" aria-label={label}>
      {chips.map((c) => (
        <Link
          key={c.key}
          href={c.href}
          aria-current={c.key === active ? "page" : undefined}
          className={`gchip${c.key === active ? " is-active" : ""}`}
          scroll={false}
        >
          {c.name}
          <span className="gtab-count">{String(c.count).padStart(2, "0")}</span>
        </Link>
      ))}
    </nav>
  );
}

"use client";

// The shop's sort: newest, price low to high, price high to low. It changes the address (category kept, back to
// page one), so the server renders the sorted page and the choice survives a reload or a shared link.
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import type { GearSort } from "@/lib/server/catalog";

const OPTIONS: { value: GearSort; label: string }[] = [
  { value: "newest", label: "Newest" },
  { value: "price-asc", label: "Price: low to high" },
  { value: "price-desc", label: "Price: high to low" },
];

export function GearSortSelect({ value }: { value: GearSort }) {
  const router = useRouter();
  const pathname = usePathname();
  const params = useSearchParams();

  return (
    <label className="gsort">
      <span className="gsort-label">Sort</span>
      <select
        className="gsort-select"
        aria-label="Sort products"
        value={value}
        onChange={(e) => {
          const next = new URLSearchParams(params.toString());
          next.delete("page");
          if (e.target.value === "newest") next.delete("sort");
          else next.set("sort", e.target.value);
          const qs = next.toString();
          router.push(qs ? `${pathname}?${qs}` : pathname, { scroll: false });
        }}
      >
        {OPTIONS.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
    </label>
  );
}

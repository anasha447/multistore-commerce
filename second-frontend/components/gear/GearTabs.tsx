// The category tabs above a gear grid: the store's own categories, in the order staff set, each with its count.
// On the home page they switch the grid in place (buttons); in the shop they are links (the category is in the address).
import Link from "next/link";

export interface GearTab {
  key: string;
  name: string;
  count: number | null;
  href?: string;
}

const pad = (n: number) => String(n).padStart(2, "0");

function Inner({ tab }: { tab: GearTab }) {
  return (
    <>
      <span className="gtab-name">{tab.name}</span>
      {tab.count !== null && <span className="gtab-count">{pad(tab.count)}</span>}
    </>
  );
}

export function GearTabs({
  tabs,
  active,
  onSelect,
  label,
  controls,
}: {
  tabs: GearTab[];
  active: string;
  onSelect?: (key: string) => void;
  label: string;
  /** id of the panel the tabs switch (home page) */
  controls?: string;
}) {
  if (onSelect) {
    return (
      <div className="gtabs" role="tablist" aria-label={label}>
        {tabs.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={t.key === active}
            aria-controls={controls}
            className={`gtab${t.key === active ? " is-active" : ""}`}
            onClick={() => onSelect(t.key)}
          >
            <Inner tab={t} />
          </button>
        ))}
      </div>
    );
  }
  return (
    <nav className="gtabs" aria-label={label}>
      {tabs.map((t) => (
        <Link
          key={t.key}
          href={t.href ?? "#"}
          aria-current={t.key === active ? "page" : undefined}
          className={`gtab${t.key === active ? " is-active" : ""}`}
          scroll={false}
        >
          <Inner tab={t} />
        </Link>
      ))}
    </nav>
  );
}

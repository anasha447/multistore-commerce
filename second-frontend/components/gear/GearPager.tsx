// ← 01 / 03 →: the pager under a gear grid. The home grid moves with buttons (no reload); the shop moves with
// links, so the page is in the address and the back button works.
import Link from "next/link";

const pad = (n: number) => String(n).padStart(2, "0");

type Props = { page: number; totalPages: number } & (
  | { onGo: (page: number) => void; hrefFor?: never; busy?: boolean }
  | { hrefFor: (page: number) => string; onGo?: never; busy?: never }
);

function Arrow({ dir }: { dir: "prev" | "next" }) {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
      <path d={dir === "prev" ? "M19 12H5m6-6-6 6 6 6" : "M5 12h14m-6-6 6 6-6 6"} strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export function GearPager(props: Props) {
  const { page, totalPages } = props;
  if (totalPages <= 1) return null;
  const prev = page > 0 ? page - 1 : null;
  const next = page < totalPages - 1 ? page + 1 : null;

  const control = (target: number | null, dir: "prev" | "next") => {
    const label = dir === "prev" ? "Previous page" : "Next page";
    if (target === null) {
      return (
        <span className="gp-btn is-off" aria-hidden="true">
          <Arrow dir={dir} />
        </span>
      );
    }
    if (props.hrefFor) {
      return (
        <Link className="gp-btn" href={props.hrefFor(target)} aria-label={label}>
          <Arrow dir={dir} />
        </Link>
      );
    }
    return (
      <button className="gp-btn" type="button" aria-label={label} disabled={props.busy} onClick={() => props.onGo(target)}>
        <Arrow dir={dir} />
      </button>
    );
  };

  return (
    <nav className="gp" aria-label="Pages">
      {control(prev, "prev")}
      <span className="gp-count" aria-live="polite">
        <b>{pad(page + 1)}</b> / {pad(totalPages)}
      </span>
      {control(next, "next")}
    </nav>
  );
}

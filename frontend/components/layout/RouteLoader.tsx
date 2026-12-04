// While the next page loads inside the site: Matessa's gourd pouring, on the page's own colour. The full green
// screen is only for entering the site (SiteLoader). Used by app/loading.tsx and app/admin/loading.tsx.
import "./site-loader.css";

export function RouteLoader({ inline = false }: { inline?: boolean }) {
  return (
    <div className={`route-loader${inline ? " route-loader--inline" : ""}`} role="status">
      <div className="sl-mark" aria-hidden="true">
        <span className="sl-ghost" />
        <span className="sl-fill">
          <span className="sl-liquid" />
        </span>
      </div>
      <span className="sl-sr">Loading…</span>
    </div>
  );
}

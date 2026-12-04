// While the next page loads inside the site: only the winged helmet beating its wings, on the page's own colour.
// The full field with telemetry is only for entering the site (SiteLoader). Used by app/loading.tsx and
// app/admin/loading.tsx.
import { Craft } from "./SiteLoader";
import "./site-loader.css";

export function RouteLoader({ inline = false }: { inline?: boolean }) {
  return (
    <div className={`ad-route-loader${inline ? " ad-route-loader--inline" : ""}`} role="status">
      <Craft />
      <span className="adl-sr">Loading…</span>
    </div>
  );
}

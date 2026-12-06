import Link from "next/link";
import { footerColumns } from "@/lib/stubs/home-desktop";

/** Desktop footer: the brand on the left, two columns of links on the right, the copyright underneath. */
export function DesktopFooter() {
  return (
    <footer className="dk-footer">
      <div className="dk-footer-inner">
        <div className="dk-foot-brand">
          <div className="logo-mark" role="img" aria-label="Adventure Dose logo" />
          <p>
            Gear that&apos;s been there. Each piece tied to a story and built to ride.
          </p>
        </div>
        <div className="dk-foot-links">
          {footerColumns.map((col) => (
            <nav key={col.title} className="dk-foot-col" aria-label={col.title}>
              <h3>{col.title}</h3>
              {col.links.map((link) => (
                <Link key={link.label} href={link.href}>
                  {link.label}
                </Link>
              ))}
            </nav>
          ))}
        </div>
      </div>
      <div className="dk-footer-bar">
        <span>© 2026 Adventure Dose</span>
      </div>
    </footer>
  );
}

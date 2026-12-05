import type { ReactNode } from "react";
import { TopBar } from "./TopBar";
import { Footer } from "./Footer";

/** Mobile app shell: 430px-max column with a sticky top bar (its menu holds all navigation; there is no bottom tab
 *  bar). On the home page the hero fills the screen and the top bar is only a floating menu button (`heroTop`).
 *  `data-quickadd="off"` matches the design (quick-add buttons hidden by default). */
export function Shell({
  children,
  footer = true,
  heroTop = false,
}: {
  children: ReactNode;
  footer?: boolean;
  heroTop?: boolean;
}) {
  return (
    <div className={`shell${heroTop ? " shell-hero-top" : ""}`} data-quickadd="off">
      <TopBar menuOnly={heroTop} />
      {children}
      {footer && <Footer />}
    </div>
  );
}

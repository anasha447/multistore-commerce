import type { ReactNode } from "react";
import { TopBar } from "./TopBar";
import { TabBar } from "./TabBar";
import { Footer } from "./Footer";

/** Mobile app shell: 430px-max column with sticky top bar and fixed bottom tab bar. On the home page the hero fills
 *  the screen: no tab bar, and the top bar is only a floating menu button (`heroTop`).
 *  `data-quickadd="off"` matches the design (quick-add buttons hidden by default). */
export function Shell({
  children,
  footer = true,
  tabBar = true,
  heroTop = false,
}: {
  children: ReactNode;
  footer?: boolean;
  tabBar?: boolean;
  heroTop?: boolean;
}) {
  return (
    <div className={`shell${tabBar ? "" : " shell-no-tabbar"}${heroTop ? " shell-hero-top" : ""}`} data-quickadd="off">
      <TopBar menuOnly={heroTop} />
      {children}
      {footer && <Footer />}
      {tabBar && <TabBar />}
    </div>
  );
}

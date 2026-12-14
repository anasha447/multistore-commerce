import type { ReactNode } from "react";
import { pageMetadata } from "@/lib/seo";

export const metadata = pageMetadata("Track an order", "Where's your gear? Track an Adventure Dose order with its number and your email.", "/track");

export default function TrackLayout({ children }: { children: ReactNode }) {
  return children;
}

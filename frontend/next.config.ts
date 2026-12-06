import type { NextConfig } from "next";
import { securityHeaders } from "./lib/security/headers.mjs";

// /media/* (uploaded product images) is passed to the backend by app/media/[...path]/route.ts, which reads the
// backend's address at run time; a rewrite here would be fixed at build time.
const nextConfig: NextConfig = {
  // Emit a self-contained server bundle (.next/standalone) so the app ships as a small
  // Docker image (see frontend/Dockerfile). No effect on `next dev`.
  output: "standalone",
  // CSP, framing, sniffing, referrer and HSTS for every route (lib/security/headers.mjs).
  poweredByHeader: false,
  async headers() {
    return [{ source: "/:path*", headers: securityHeaders }];
  },
};

export default nextConfig;

// Load tests (TESTING 5) against the stack, with k6 in a container on the store's own network.
//   node scripts/load/load.mjs browse     50 shoppers for 10 minutes, then cached reads at the app (DURATION=2m to shorten)
//   node scripts/load/load.mjs checkout   10 guest checkouts a second for a minute, one variant, more orders than stock
// Prints k6's summary and the most memory each container used during the run.
// On a workstation the numbers are a rehearsal: the targets are for the 4 GB server, measured there before launch.
import { spawn, execFileSync } from "node:child_process";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL("../..", import.meta.url));
const K6 = "grafana/k6:2.4.0@sha256:d41bb79cd8de5a7ad619b53570e3712633e8bff0937010a5c6c57a4747e7a276";
const which = process.argv[2];
if (!["browse", "checkout"].includes(which)) {
  console.error("browse | checkout");
  process.exit(2);
}
const store = process.env.STORE ?? "matessa";
const settings = Object.fromEntries(readFileSync(`${root}deploy/local/${store}.env`, "utf8").split(/\r?\n/)
  .filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
const platform = Object.fromEntries(readFileSync(`${root}deploy/local/platform.env`, "utf8").split(/\r?\n/)
  .filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));

const env = {
  STORE: store, APP: `http://${store}-app:8080`, HOST: platform[`${store.toUpperCase()}_DOMAIN`],
  ADMIN_EMAIL: settings.ADMIN_EMAIL, ADMIN_PASSWORD: settings.ADMIN_PASSWORD,
  ...Object.fromEntries(["DURATION", "SHOPPERS", "RATE", "STOCK"].filter((k) => process.env[k]).map((k) => [k, process.env[k]])),
};

// the most memory each container used, sampled every 5 seconds
const peak = {};
const sample = () => {
  for (const line of execFileSync("docker", ["stats", "--no-stream", "--format", "{{.Name}} {{.CPUPerc}} {{.MemUsage}}"], { encoding: "utf8" }).split("\n")) {
    const m = line.match(/^shop-(\S+)-1 ([\d.]+)% ([\d.]+)(MiB|GiB) \/ ([\d.]+)(MiB|GiB)/);
    if (!m) continue;
    const cpu = Number(m[2]), used = Number(m[3]) * (m[4] === "GiB" ? 1024 : 1), limit = Number(m[5]) * (m[6] === "GiB" ? 1024 : 1);
    peak[m[1]] = { used: Math.max(peak[m[1]]?.used ?? 0, used), limit, cpu: Math.max(peak[m[1]]?.cpu ?? 0, cpu) };
  }
};
const timer = setInterval(sample, 5000);

const args = ["run", "--rm", "--network", `shop_${store}-net`, "-v", `${root}scripts/load:/load:ro`,
  ...Object.entries(env).flatMap(([k, v]) => ["-e", `${k}=${v}`]), K6, "run", "--quiet", `/load/${which}.js`];
const k6 = spawn("docker", args, { stdio: "inherit" });
k6.on("exit", (code) => {
  clearInterval(timer);
  sample();
  console.log("\nmost memory used during the run");
  for (const [name, { used, limit, cpu }] of Object.entries(peak).sort()) {
    console.log(`  ${name.padEnd(14)} ${used.toFixed(0).padStart(5)} of ${limit.toFixed(0)} MB  ${(100 * used / limit).toFixed(0).padStart(3)}%   CPU ${cpu.toFixed(0)}%`);
  }
  process.exit(code ?? 1);
});

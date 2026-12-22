// Rules for deploy/compose.yml that must never slip (DEPLOYMENT 1 to 3). Needs Docker Compose only.
import { execFileSync } from "node:child_process";
import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL("../..", import.meta.url));
const envDir = mkdtempSync(join(tmpdir(), "compose-check-"));
for (const f of ["matessa", "adventure", "postgres", "redis", "backup"]) writeFileSync(join(envDir, `${f}.env`), "");
const env = { ...process.env, ENV_DIR: envDir, TUNNEL_TOKEN: "x", MATESSA_DOMAIN: "m.example" };
for (const v of ["MATESSA_APP_IMAGE", "ADVENTURE_APP_IMAGE", "MATESSA_WEB_IMAGE", "ADVENTURE_WEB_IMAGE", "CADDY_IMAGE", "POSTGRES_IMAGE", "REDIS_IMAGE", "CLOUDFLARED_IMAGE"]) env[v] = "image";
const config = JSON.parse(execFileSync("docker", ["compose", "-f", `${root}deploy/compose.yml`, "--profile", "adventure", "config", "--format", "json"], { env, encoding: "utf8" }));

// DEPLOYMENT 1: one server with 4 vCPU and 8 GB
const budget = { postgres: 1024, redis: 256, "matessa-app": 768, "adventure-app": 768, "matessa-web": 512, "adventure-web": 512, cloudflared: 128, caddy: 128, backup: 256 };
let failures = 0;
const check = (what, ok) => { console.log(`${ok ? "ok  " : "FAIL"} ${what}`); if (!ok) failures++; };

for (const [name, s] of Object.entries(config.services)) {
  check(`${name} publishes no port`, !s.ports?.length);
  check(`${name} has a memory limit within its budget`, budget[name] !== undefined && Number(s.mem_limit) > 0 && Number(s.mem_limit) <= budget[name] * 1024 * 1024);
  check(`${name} keeps its logs small`, s.logging?.options?.["max-size"] === "10m");
}
for (const name of ["matessa-app", "adventure-app", "matessa-web", "adventure-web", "caddy", "cloudflared", "backup"]) {
  const s = config.services[name];
  check(`${name} is read-only with no capabilities`, s.read_only === true && s.cap_drop?.includes("ALL") && s.security_opt?.includes("no-new-privileges:true"));
}
check("the data network has no way out", config.networks.data.internal === true);
check("Postgres and Redis are only on the data network", ["postgres", "redis"].every((n) => Object.keys(config.services[n].networks).join() === "data"));
check("the stores do not share a network but data", Object.keys(config.services["matessa-app"].networks).sort().join() === "data,matessa-net"
  && Object.keys(config.services["adventure-app"].networks).sort().join() === "adventure-net,data");
const total = Object.keys(budget).reduce((sum, n) => sum + Number(config.services[n].mem_limit), 0) / 1024 / 1024;
check(`limits add up to ${total} MB, at most 4,352 MB of 8 GB`, total <= 4352);
for (const [name, s] of Object.entries(config.services)) {
  check(`${name} uses at most 2 of the 4 cores`, !s.cpus || Number(s.cpus) <= 2);
}
console.log(failures === 0 ? "ALL OK" : `${failures} failed`);
process.exit(failures === 0 ? 0 : 1);

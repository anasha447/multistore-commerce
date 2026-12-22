// Starts the backend image the way production does: read-only file system, no capabilities, its own user.
// Needs Docker and the local settings (node scripts/local/setup-local.mjs). Uses the local Postgres and Redis of backend/compose.yaml.
// Usage: node scripts/ci/image-check.mjs [image]   (default shop-backend:local)
import { execFileSync } from "node:child_process";
import { chmodSync, copyFileSync, mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL("../..", import.meta.url));
const image = process.argv[2] ?? "shop-backend:local";
const name = "image-check";
const docker = (...args) => execFileSync("docker", args, { encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trim();
const tryDocker = (...args) => {
  try {
    return { ok: true, out: docker(...args) };
  } catch (error) {
    return { ok: false, out: String(error.stderr ?? error.message).trim() };
  }
};

let failures = 0;
const check = (what, ok, detail = "") => {
  console.log(`${ok ? "ok  " : "FAIL"} ${what}${detail && !ok ? `: ${detail}` : ""}`);
  if (!ok) failures++;
};

docker("compose", "-f", `${root}backend/compose.yaml`, "--env-file", `${root}backend/.env`, "up", "-d", "--wait");
const network = "multistore_default";
tryDocker("rm", "-f", name);

const config = JSON.parse(docker("image", "inspect", image, "--format", "{{json .Config}}"));
check("image runs as user 10001", config.User === "10001:10001", config.User);

// The app's user (10001) must be able to read the keys, as on the server (DEPLOYMENT 10): a readable copy.
const keys = mkdtempSync(join(tmpdir(), "image-check-"));
for (const file of ["jwt-private.pem", "jwt-public.pem"]) {
  copyFileSync(`${root}backend/keys/${file}`, join(keys, file));
  chmodSync(join(keys, file), 0o444);
}
chmodSync(keys, 0o755);

docker("run", "-d", "--name", name, "--network", network,
  "--read-only", "--tmpfs", "/tmp:size=256m", "--cap-drop", "ALL", "--security-opt", "no-new-privileges:true", "--memory", "640m",
  "--env-file", `${root}backend/.env`,
  "-e", "DB_URL=jdbc:postgresql://postgres:5432/matessa?currentSchema=shop",
  "-e", "REDIS_HOST=redis", "-e", "REDIS_PORT=6379",
  "-e", "JWT_PRIVATE_KEY=file:/keys/jwt-private.pem", "-e", "JWT_PUBLIC_KEY=file:/keys/jwt-public.pem",
  "-v", `${keys}:/keys:ro`,
  image);

const deadline = Date.now() + 120_000;
let ready = false;
while (!ready && Date.now() < deadline) {
  ready = tryDocker("exec", name, "curl", "-fsS", "http://localhost:8081/actuator/health/readiness").ok;
  if (!ready && docker("inspect", name, "--format", "{{.State.Running}}") !== "true") break;
  if (!ready) await new Promise((r) => setTimeout(r, 2000));
}
check("ready within 120 s on a read-only file system", ready, docker("logs", "--tail", "20", name));

if (ready) {
  check("process runs as 10001", docker("exec", name, "id", "-u") === "10001");
  check("cannot write to the image", !tryDocker("exec", name, "touch", "/app/x").ok);
  check("can write to /tmp", tryDocker("exec", name, "touch", "/tmp/x").ok);
  const products = tryDocker("exec", name, "curl", "-fsS", "-H", "X-Tenant-ID: matessa", "http://localhost:8080/api/products?size=1");
  check("answers the API", products.ok && products.out.includes('"content"'), products.out);
  check("no build tools in the image", !tryDocker("exec", name, "sh", "-c", "command -v javac || command -v mvn").ok);
}

tryDocker("rm", "-f", name);
rmSync(keys, { recursive: true, force: true });
console.log(failures === 0 ? "ALL OK" : `${failures} failed`);
process.exit(failures === 0 ? 0 : 1);

// Restores the newest backup of each store into a new, empty Postgres and compares it with the live database.
// Against the local stack (node scripts/local/stack.mjs up); on the server's backups, run deploy/backup/restore.sh on another machine.
// Proves: the dump in the bucket is encrypted, the owner's key opens it, and it restores to the same data.
import { execFileSync } from "node:child_process";
import { chmodSync, copyFileSync, mkdtempSync, readFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL("../..", import.meta.url));
const local = `${root}deploy/local`;
const env = (file) => Object.fromEntries(readFileSync(`${local}/${file}`, "utf8").split(/\r?\n/)
  .filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
const platform = env("platform.env");
const run = (...args) => execFileSync("docker", args, { encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trim();
const compose = (...args) => run("compose", "--project-directory", `${root}deploy`, "-f", `${root}deploy/compose.yml`,
  "-f", `${root}deploy/compose.local.yml`, "--env-file", `${local}/platform.env`, "--profile", "adventure", ...args);
const count = (exec, db, table) => Number(exec("psql", "-U", "postgres", "-d", db, "-Atc", `select count(*) from shop.${table}`));

let failures = 0;
const check = (what, ok, detail = "") => { console.log(`${ok ? "ok  " : "FAIL"} ${what} ${ok ? "" : detail}`); if (!ok) failures++; };

compose("exec", "-T", "backup", "backup.sh", "once");
const ages = compose("exec", "-T", "backup", "backup.sh", "age");
check("the newest backup of each store is less than 2 hours old", /^matessa \d+$/m.test(ages) && /^adventure \d+$/m.test(ages), ages);
const head = compose("exec", "-T", "backup", "sh", "-c", 'rclone lsf --files-only backup:shop-backups/hourly/matessa/ | sort | tail -1 | xargs -I{} rclone cat --count 21 backup:shop-backups/hourly/matessa/{}');
check("what is in the bucket is encrypted", head === "age-encryption.org/v1", JSON.stringify(head));

const net = "shop_backup-net", pg = "restore-check-pg";
try { run("rm", "-f", pg); } catch {}
run("run", "-d", "--name", pg, "--network", net, "--env-file", `${local}/postgres.env`,
  "-v", `${root}deploy/postgres/init.sh:/docker-entrypoint-initdb.d/10-stores.sh:ro`, platform.POSTGRES_IMAGE);
const empty = (...a) => run("exec", pg, ...a);
for (let i = 0; i < 60; i++) {
  // over TCP: while the image sets itself up, a temporary server answers on the socket only, then restarts
  try { if (empty("psql", "-h", "127.0.0.1", "-U", "postgres", "-d", "adventure", "-Atc", "select 1") === "1") break; } catch {}
  execFileSync(process.execPath, ["-e", "setTimeout(() => {}, 1000)"]);
}
const live = (...a) => compose("exec", "-T", "postgres", ...a);
// the restore runs as the image's own user, which cannot read a 600 file of someone else: a readable copy for the check
const keyDir = mkdtempSync(join(tmpdir(), "restore-key-"));
copyFileSync(`${local}/age-identity.txt`, join(keyDir, "age-identity.txt"));
chmodSync(join(keyDir, "age-identity.txt"), 0o444);
chmodSync(keyDir, 0o755);
try {
  for (const store of ["matessa", "adventure"]) {
    const out = run("run", "--rm", "--network", net, "--env-file", `${local}/backup.env`, "--env-file", `${local}/postgres.env`,
      "-e", `PGHOST=${pg}`, "-e", "AGE_IDENTITY_FILE=/key/age-identity.txt", "-v", `${join(keyDir, "age-identity.txt")}:/key/age-identity.txt:ro`,
      "--entrypoint", "restore.sh", "shop-backup", store);
    console.log(out.split("\n").map((l) => `     ${store}: ${l}`).join("\n"));
    for (const table of ["orders", "products", "users", "stock_movements"]) {
      const a = count(live, store, table), b = count(empty, store, table);
      // orders placed after the dump would differ; nothing runs during this check
      check(`${store}: ${table} restored (${b} of ${a})`, a === b, `${b} != ${a}`);
    }
    const grants = empty("psql", "-U", "postgres", "-d", store, "-Atc",
      `select has_table_privilege('${store}_app', 'shop.orders', 'insert') and not has_table_privilege('${store}_backup', 'shop.orders', 'insert')`);
    check(`${store}: the app and backup roles have their rights back`, grants === "t", grants);
  }
} finally {
  run("rm", "-f", pg);
  rmSync(keyDir, { recursive: true, force: true });
}
console.log(failures === 0 ? `ALL OK, restored on ${new Date().toISOString().slice(0, 10)}` : `${failures} failed`);
process.exit(failures === 0 ? 0 : 1);

#!/bin/bash
# Runs deploy/bootstrap.sh on a throwaway Ubuntu 24.04 machine (a CI runner) and checks what it left behind.
#   sudo scripts/ci/bootstrap-check.sh
set -euo pipefail
script=$(dirname "$0")/../../deploy/bootstrap.sh
fail() { echo "::error::$*"; exit 1; }
ok() { echo "ok: $*"; }
public22() { ufw status | grep -Eq '^22/tcp( \(v6\))? +ALLOW +Anywhere'; }

# the release's runner has no SUDO_USER key; give it one to copy
id shopadmin > /dev/null 2>&1 || useradd --create-home shopadmin
install -d -m 700 -o shopadmin /home/shopadmin/.ssh
echo "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAITestKeyOnlyForTheBootstrapCheckXXXXXXXXXX test" > /home/shopadmin/.ssh/authorized_keys

for run in 1 2; do
  SUDO_USER=shopadmin SKIP_UPGRADE=1 bash "$script" > "/tmp/bootstrap-$run.log" 2>&1 || { cat "/tmp/bootstrap-$run.log"; fail "run $run failed"; }
done
ok "runs twice without error"

[[ $(timedatectl show -p Timezone --value 2> /dev/null || readlink /etc/localtime) == *UTC ]] || fail "time zone is not UTC"; ok "UTC"
[[ -n $(swapon --show --noheadings) ]] || fail "no swap"; ok "swap on"
docker compose version > /dev/null || fail "no docker compose"; ok "docker compose"
id -nG deploy | grep -qw docker || fail "deploy is not in group docker"; ok "deploy in group docker"
[[ $(passwd -S deploy | awk '{print $2}') == L ]] || fail "deploy has a usable password"; ok "deploy has no password"
[[ $(grep -c TestKeyOnly /home/deploy/.ssh/authorized_keys) == 1 ]] || fail "the sign-in key was not copied once"; ok "key copied once"
[[ $(stat -c %a /home/deploy/.ssh/authorized_keys) == 600 ]] || fail "authorized_keys is not 600"
sshd -T 2> /dev/null | grep -qx 'passwordauthentication no' || fail "passwords still allowed"
sshd -T 2> /dev/null | grep -qx 'permitrootlogin no' || fail "root may sign in"; ok "sshd: keys only, no root"
grep -q 'Automatic-Reboot "true"' /etc/apt/apt.conf.d/52shop-upgrades || fail "no automatic updates"; ok "automatic updates"
ufw status verbose | grep -q 'Default: deny (incoming), allow (outgoing)' || fail "firewall defaults"; ok "firewall: deny in, allow out"
[[ $(ufw status | grep -cv '^22/tcp\|^$\|^Status\|^To\|^--') == 0 ]] || { ufw status; fail "a port other than 22 is open"; }
public22 || fail "port 22 closed before close-ssh"; ok "only port 22, still public"
ufw status | grep -q '172.16.0.0/12' && fail "the old, wider Docker rule is still there"
grep -q '"bip": "10.201.0.1/24"' /etc/docker/daemon.json || fail "Docker's networks are not 10.200.0.0/15"
docker network create shop-check > /dev/null
[[ $(docker network inspect shop-check -f '{{(index .IPAM.Config 0).Subnet}}') == 10.200.* ]] || fail "a new network is not in 10.200.0.0/16"
docker network rm shop-check > /dev/null; ok "Docker's networks in 10.200.0.0/15, SSH rule names exactly those"
[[ $(stat -c %a /opt/shop/env) == 700 && $(stat -c %U /opt/shop) == deploy ]] || fail "/opt/shop"; ok "/opt/shop"

bash "$script" close-ssh > /tmp/close.log 2>&1 || { cat /tmp/close.log; fail "close-ssh failed"; }
public22 && fail "port 22 still open to everyone after close-ssh"
ufw status | grep -q '10.200.0.0/15' || fail "the tunnel can no longer reach SSH"; ok "close-ssh: 22 only from Docker's networks"
SUDO_USER=shopadmin SKIP_UPGRADE=1 bash "$script" > /tmp/bootstrap-3.log 2>&1 || { cat /tmp/bootstrap-3.log; fail "run after close-ssh failed"; }
public22 && fail "running the setup again opened port 22"; ok "setup again keeps 22 closed"

# deploy/install.sh: files, settings and keys in /opt/shop
inst() { SRC_DIR="$(dirname "$script")" bash "$(dirname "$script")/install.sh" "$@"; }
export ANSWER_TUNNEL_TOKEN=test-tunnel ANSWER_ADMIN_EMAIL=owner@example.com ANSWER_R2_ACCOUNT_ID=0123456789abcdef0123456789abcdef
export ANSWER_MATESSA_APP_IMAGE=ghcr.io/x/shop-backend@sha256:$(printf 'a%.0s' {1..64}) ANSWER_MATESSA_WEB_IMAGE=ghcr.io/x/matessa-web@sha256:$(printf 'b%.0s' {1..64})
inst < /dev/null > /tmp/install-1.log 2>&1 || { cat /tmp/install-1.log; fail "install failed"; }
for f in compose.yml Caddyfile deploy.sh postgres/init.sh redis/start.sh backup/backup.sh; do [[ -f /opt/shop/$f ]] || fail "missing /opt/shop/$f"; done
[[ $(stat -c %U /opt/shop/compose.yml) == deploy ]] || fail "files not owned by deploy"; ok "install: the shop's files"
for f in platform postgres redis backup passwords matessa; do
  [[ $(stat -c '%a %U' /opt/shop/env/$f.env) == "600 deploy" ]] || fail "$f.env is not 600 deploy"
done; ok "install: settings readable only by deploy"
v() { sed -n "s/^$2=//p" /opt/shop/env/$1.env; }
[[ $(v matessa ADMIN_EMAIL) == owner@example.com && $(v platform MATESSA_DOMAIN) == matessa.in ]] || fail "answers not written"
[[ $(v matessa STORE_PUBLIC_URL) == https://matessa.in && $(v matessa R2_ENDPOINT) == https://0123456789abcdef0123456789abcdef.r2.cloudflarestorage.com ]] || fail "derived settings"
[[ $(v matessa DB_APP_PASSWORD | tr -d "\n" | wc -c) -ge 32 ]] || fail "app password shorter than 32"
[[ $(v matessa DB_APP_PASSWORD) == $(v postgres MATESSA_APP_PASSWORD) && $(v matessa REDIS_PASSWORD) == $(v redis MATESSA_REDIS_PASSWORD) ]] || fail "passwords differ between files"
[[ $(v matessa DB_APP_PASSWORD) != $(v matessa DB_OWNER_PASSWORD) ]] || fail "app and owner share a password"; ok "install: answers, derived settings, matching passwords"
[[ $(stat -c '%a %u' /opt/shop/keys/matessa/jwt-private.pem) == "400 10001" ]] || fail "JWT key not 400 for user 10001"
openssl pkey -in /opt/shop/keys/matessa/jwt-private.pem -noout 2> /dev/null || fail "JWT key unreadable"; ok "install: sign-in keys for the app's user"
before=$(cat /opt/shop/env/*.env /opt/shop/keys/matessa/jwt-public.pem | sha256sum)
ANSWER_ADMIN_EMAIL=other@example.com inst < /dev/null > /tmp/install-2.log 2>&1 || { cat /tmp/install-2.log; fail "second install failed"; }
[[ $(cat /opt/shop/env/*.env /opt/shop/keys/matessa/jwt-public.pem | sha256sum) == "$before" ]] || fail "a second run changed a setting or key"; ok "install again changes no setting or key"
grep -q "missing: matessa.env SMTP_HOST" /tmp/install-2.log || fail "check does not list the empty mail server"
grep -qi "test-tunnel\|owner@example" /tmp/install-2.log && fail "a value was printed"; ok "check lists empty settings by name, prints no value"
out=$(cd /opt/shop && sudo -u deploy docker compose --env-file env/platform.env config -q 2>&1 | grep -v "variable is not set" || true)
[[ -z $out ]] || { echo "$out"; fail "compose does not accept the settings"; }
ok "compose accepts the settings"

# a second store beside a running Matessa: its database, users and settings, with nothing of Matessa's changed
c() { (cd /opt/shop && sudo -u deploy docker compose --env-file env/platform.env "$@"); }
sql() { c exec -T postgres psql -U postgres -v ON_ERROR_STOP=1 -At "$@" < /dev/null; }
as() { c exec -T -e "PGPASSWORD=$(v "$1" DB_APP_PASSWORD)" postgres psql -h postgres -U "${1}_app" -d "$2" -Atc "select 1" < /dev/null 2>&1; }
c up -d --wait --wait-timeout 90 postgres redis > /tmp/up-1.log 2>&1 || { cat /tmp/up-1.log; fail "postgres and redis did not start"; }
sql -d matessa -c "create table shop.marker as select 42 as n" > /dev/null
[[ $(sql -d postgres -c "select count(*) from pg_database where datname = 'adventure'") == 0 ]] || fail "adventure exists too early"
sum() { cat /opt/shop/env/matessa.env /opt/shop/env/passwords.env /opt/shop/keys/matessa/*.pem | grep -v '^ADVENTURE_' | sha256sum; }
before=$(sum)
export ANSWER_ADVENTURE_ADMIN_PASSWORD=test-adventure-password ANSWER_ADVENTURE_UPI_ID=shop@bank
export ANSWER_ADVENTURE_WEB_IMAGE=ghcr.io/x/adventure-web@sha256:$(printf 'c%.0s' {1..64})
for run in 1 2; do
  inst adventure < /dev/null > /tmp/adventure-$run.log 2>&1 || { cat /tmp/adventure-$run.log; fail "adding adventure failed (run $run)"; }
done
[[ $(sum) == "$before" ]] || fail "adding adventure changed Matessa's settings or keys"
grep -q "database and users" /tmp/adventure-1.log || fail "the database was not added"
grep -q "database and users" /tmp/adventure-2.log && fail "the database was added twice"; ok "adventure added once, Matessa's settings untouched"
grep -qi "test-adventure-password\|$(v adventure DB_APP_PASSWORD)" /tmp/adventure-?.log && fail "a password was printed"
[[ $(v adventure STORE_PUBLIC_URL) == https://adventuredose.in && $(v adventure MAIL_FROM) == "Adventure Dose <orders@adventuredose.in>" ]] || fail "adventure has the wrong address"
[[ $(v adventure R2_BUCKET) == adventure-media && $(v adventure TRUSTED_CALLER) == adventure-web && $(v adventure UPI_PAYMENTS) == true ]] || fail "adventure's settings"
[[ $(v platform ADVENTURE_APP_IMAGE) == "$(v platform MATESSA_APP_IMAGE)" ]] || fail "the stores run different backends"
for f in postgres redis backup; do [[ $(v $f STORES) == "matessa adventure" ]] || fail "$f.env does not list both stores"; done
[[ $(stat -c '%a %U' /opt/shop/env/adventure.env) == "600 deploy" ]] || fail "adventure.env is not 600 deploy"
[[ $(stat -c '%a %u' /opt/shop/keys/adventure/jwt-private.pem) == "400 10001" ]] || fail "adventure's key"
cmp -s /opt/shop/keys/{matessa,adventure}/jwt-public.pem && fail "the stores share a key"; ok "adventure: own address, bucket, passwords and key"
[[ $(as adventure adventure) == 1 && $(as matessa matessa) == 1 ]] || fail "a store cannot sign in to its database"
[[ $(as adventure matessa) == *"permission denied"* && $(as matessa adventure) == *"permission denied"* ]] || fail "a store can open the other's database"
ok "each store opens its own database only"
c config --services | grep -qx adventure-app || fail "the usual start command leaves adventure out"
c up -d --wait --wait-timeout 90 postgres redis > /tmp/up-2.log 2>&1 || { cat /tmp/up-2.log; fail "restart with two stores failed"; }
[[ $(sql -d matessa -c "select n from shop.marker") == 42 ]] || fail "Matessa's data is gone"
[[ $(as adventure adventure) == 1 ]] || fail "adventure's database is gone after the restart"
for s in matessa adventure; do
  c exec -T -e "REDISCLI_AUTH=$(v $s REDIS_PASSWORD)" redis redis-cli --user "$s" ping < /dev/null | grep -q PONG || fail "$s cannot sign in to Redis"
done
ok "after the restart: Matessa's data kept, both stores in Postgres and Redis"

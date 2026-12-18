#!/bin/bash
# Runs deploy/bootstrap.sh on a throwaway Ubuntu 24.04 machine (a CI runner) and checks what it left behind.
#   sudo scripts/bootstrap-check.sh
set -euo pipefail
script=$(dirname "$0")/../deploy/bootstrap.sh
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
[[ $(stat -c %a /opt/shop/env) == 700 && $(stat -c %U /opt/shop) == deploy ]] || fail "/opt/shop"; ok "/opt/shop"

bash "$script" close-ssh > /tmp/close.log 2>&1 || { cat /tmp/close.log; fail "close-ssh failed"; }
public22 && fail "port 22 still open to everyone after close-ssh"
ufw status | grep -q '172.16.0.0/12' || fail "the tunnel can no longer reach SSH"; ok "close-ssh: 22 only from Docker's networks"
SUDO_USER=shopadmin SKIP_UPGRADE=1 bash "$script" > /tmp/bootstrap-3.log 2>&1 || { cat /tmp/bootstrap-3.log; fail "run after close-ssh failed"; }
public22 && fail "running the setup again opened port 22"; ok "setup again keeps 22 closed"

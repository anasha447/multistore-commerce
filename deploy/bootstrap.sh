#!/bin/bash
# Prepares a new Ubuntu 24.04 server for the shop (DEPLOYMENT 10, #66). Safe to run again.
#   sudo ./bootstrap.sh            first setup; port 22 stays open so you can still sign in
#   sudo ./bootstrap.sh close-ssh  once "ssh ssh.<domain>" works through Cloudflare Access: port 22 closes
# What it does: updates, automatic security updates (with a restart at 21:30 UTC, 03:00 in India, when one is needed),
# time zone UTC, 2 GB swap, Docker from Docker's own repository, user "deploy" (SSH keys only), sign-in by key only,
# a firewall that lets nothing in except SSH (and only from Docker's own networks after close-ssh), /opt/shop.
# Azure: its own firewall (the NSG) sits in front; close port 22 there too. Outbound stays open: Azure's agent,
# updates and the tunnel all go out.
set -euo pipefail

mode=${1:-setup}
[[ $mode == setup || $mode == close-ssh ]] || { echo "usage: bootstrap.sh [close-ssh]" >&2; exit 2; }
((EUID == 0)) || { echo "run with sudo" >&2; exit 1; }
say() { echo "== $*"; }
export DEBIAN_FRONTEND=noninteractive
# Docker's networks get addresses from 10.200.0.0/15 only (daemon.json below), so the SSH rule can name them exactly.
# The usual 172.16.0.0/12 would also cover Azure's own virtual network (172.16.0.0/24 here).
docker_nets=10.200.0.0/15
old_docker_nets=172.16.0.0/12
# written by close-ssh, so running the setup again does not open port 22 again
closed=/etc/shop-ssh-closed

ssh_rules() {
  ufw allow from "$docker_nets" to any port 22 proto tcp comment 'ssh through the tunnel' > /dev/null
  ufw --force delete allow from "$old_docker_nets" to any port 22 proto tcp > /dev/null 2>&1 || true
}

if [[ $mode == close-ssh ]]; then
  say "port 22: only from Docker's networks (the tunnel)"
  ssh_rules
  for _ in 1 2 3; do
    ufw status | grep -Eq '^22/tcp( \(v6\))? +ALLOW +Anywhere' || break
    ufw --force delete allow 22/tcp > /dev/null
  done
  touch "$closed"
  ufw status verbose
  echo "Now remove the SSH (22) inbound rule in Azure: VM, Networking, inbound port rules."
  exit 0
fi

say "updates"
apt-get update -q
# SKIP_UPGRADE=1 only for the test on a CI runner, which has hundreds of packages
[[ -n ${SKIP_UPGRADE:-} ]] || apt-get -y -q -o Dpkg::Options::=--force-confold upgrade
apt-get -y -q install ca-certificates curl gnupg ufw unattended-upgrades openssh-server

say "automatic security updates"
cat > /etc/apt/apt.conf.d/52shop-upgrades <<'CONF'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
Unattended-Upgrade::Automatic-Reboot "true";
Unattended-Upgrade::Automatic-Reboot-Time "21:30";
CONF

say "time zone UTC"
timedatectl set-timezone UTC 2> /dev/null || ln -sf /usr/share/zoneinfo/UTC /etc/localtime

if [[ -z $(swapon --show --noheadings) ]]; then
  say "2 GB swap"
  fallocate -l 2G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile > /dev/null
  swapon /swapfile
  grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
else
  say "swap already on"
fi
echo 'vm.swappiness=10' > /etc/sysctl.d/60-shop.conf
sysctl -q --system

if docker compose version > /dev/null 2>&1; then
  say "Docker already installed: $(docker --version)"
else
  say "Docker from Docker's own repository"
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  # shellcheck source=/dev/null
  codename=$(. /etc/os-release && echo "$VERSION_CODENAME")
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $codename stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update -q
  apt-get -y -q install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
say "Docker's networks: 10.200.0.0/15"
python3 - <<'PY'
import json, os
path = "/etc/docker/daemon.json"
conf = json.load(open(path)) if os.path.exists(path) else {}
want = {"bip": "10.201.0.1/24", "default-address-pools": [{"base": "10.200.0.0/16", "size": 24}]}
if any(conf.get(k) != v for k, v in want.items()):
    conf.update(want)
    os.makedirs("/etc/docker", exist_ok=True)
    json.dump(conf, open(path, "w"), indent=2)
    open("/run/shop-docker-changed", "w").close()
PY
if [[ -e /run/shop-docker-changed ]]; then
  rm -f /run/shop-docker-changed
  # only networks made from now on use the new range; the shop's networks are made when it first starts
  systemctl restart docker
fi
systemctl enable --now docker > /dev/null 2>&1 || true

say "user deploy"
id deploy > /dev/null 2>&1 || useradd --create-home --shell /bin/bash deploy
usermod -aG docker deploy
passwd -l deploy > /dev/null
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
keys=/home/deploy/.ssh/authorized_keys
touch "$keys"
# the key you signed in with also opens "deploy"; the release's own key is added later
if [[ -n ${SUDO_USER:-} && $SUDO_USER != root && -f /home/$SUDO_USER/.ssh/authorized_keys ]]; then
  while read -r line; do
    [[ -z $line ]] || grep -qxF "$line" "$keys" || echo "$line" >> "$keys"
  done < "/home/$SUDO_USER/.ssh/authorized_keys"
fi
chown deploy:deploy "$keys"
chmod 600 "$keys"

say "sign-in by key only, no root"
cat > /etc/ssh/sshd_config.d/10-shop.conf <<'CONF'
PasswordAuthentication no
KbdInteractiveAuthentication no
PermitRootLogin no
PubkeyAuthentication yes
MaxAuthTries 3
X11Forwarding no
CONF
install -d -m 755 /run/sshd  # sshd checks it; it exists only while ssh runs
sshd -t
systemctl reload ssh 2> /dev/null || systemctl reload sshd 2> /dev/null || true

say "firewall: nothing in but SSH, everything out"
ufw default deny incoming > /dev/null
ufw default allow outgoing > /dev/null
ssh_rules
if [[ ! -e $closed ]]; then
  # until close-ssh: also from anywhere, so this sign-in keeps working (the Azure NSG limits it to your address)
  ufw allow 22/tcp comment 'ssh until close-ssh' > /dev/null
fi
ufw --force enable > /dev/null

say "/opt/shop"
install -d -m 755 -o deploy -g deploy /opt/shop
install -d -m 700 -o deploy -g deploy /opt/shop/env
install -d -m 755 -o deploy -g deploy /opt/shop/keys

ufw status verbose
echo
echo "Done. Next: copy the deploy/ files to /opt/shop, then follow the tunnel steps (CLOUDFLARE 5 and 8)."

#!/usr/bin/env bash
# ROOTSUNNYLAB • Pterodactyl Blueprint Installer
# Clean, animated, distro-aware installer.
# Official Blueprint release: https://github.com/BlueprintFramework/framework/releases/latest

set -Eeuo pipefail
IFS=$'\n\t'

VERSION="1.0.0"
PTERODACTYL_DIRECTORY="${PTERODACTYL_DIRECTORY:-/var/www/pterodactyl}"
BLUEPRINT_RELEASE_URL="https://github.com/BlueprintFramework/framework/releases/latest/download/release.zip"
NODE_MAJOR="22"

if [[ -t 1 ]]; then
  BOLD='\033[1m'; DIM='\033[2m'; RESET='\033[0m'; WHITE='\033[97m'; GRAY='\033[90m'
  GREEN='\033[92m'; YELLOW='\033[93m'; RED='\033[91m'; CYAN='\033[96m'
else
  BOLD=''; DIM=''; RESET=''; WHITE=''; GRAY=''; GREEN=''; YELLOW=''; RED=''; CYAN=''
fi

fail(){ printf '\n%s✕ ERROR:%s %s\n' "$RED" "$RESET" "$*" >&2; exit 1; }
info(){ printf '%s│%s %s\n' "$GRAY" "$RESET" "$*"; }
step(){ printf '\n%s◆%s %s%s%s\n' "$WHITE" "$RESET" "$BOLD" "$*" "$RESET"; }
ok(){ printf '%s✓%s %s\n' "$GREEN" "$RESET" "$*"; }
warn(){ printf '%s!%s %s\n' "$YELLOW" "$RESET" "$*"; }
command_exists(){ command -v "$1" >/dev/null 2>&1; }
as_root(){ [[ $EUID -eq 0 ]] && "$@" || sudo "$@"; }

run(){
  local label="$1"; shift
  local tmp; tmp="$(mktemp)"
  printf '%s  • %s%s\n' "$GRAY" "$label" "$RESET"
  if "$@" >"$tmp" 2>&1; then
    ok "$label"
  else
    cat "$tmp" >&2 || true
    rm -f "$tmp"
    fail "$label failed."
  fi
  rm -f "$tmp"
}

clear 2>/dev/null || true
cat <<'EOF'

██████╗  ██████╗  ██████╗ ████████╗███████╗██╗   ██╗███╗   ██╗██╗  ██╗██╗   ██╗
██╔══██╗██╔═══██╗██╔═══██╗╚══██╔══╝██╔════╝██║   ██║████╗  ██║██║  ██║╚██╗ ██╔╝
██████╔╝██║   ██║██║   ██║   ██║   ███████╗██║   ██║██╔██╗ ██║███████║ ╚████╔╝
██╔══██╗██║   ██║██║   ██║   ██║   ╚════██║██║   ██║██║╚██╗██║██╔══██║  ╚██╔╝
██║  ██║╚██████╔╝╚██████╔╝   ██║   ███████║╚██████╔╝██║ ╚████║██║  ██║   ██║
╚═╝  ╚═╝ ╚═════╝  ╚═════╝    ╚═╝   ╚══════╝ ╚═════╝ ╚═╝  ╚═══╝╚═╝  ╚═╝   ╚═╝

                 P T E R O D A C T Y L   B L U E P R I N T
                    ROOTSUNNYLAB • INSTALLER
EOF
printf '\n%sVersion %s  •  Animated • Distro-aware • Idempotent%s\n' "$DIM" "$VERSION" "$RESET"

step "Preflight checks"
[[ "$(uname -s)" == "Linux" ]] || fail "Linux is required."
command_exists sudo || [[ $EUID -eq 0 ]] || fail "sudo is required when not running as root."

if [[ ! -d "$PTERODACTYL_DIRECTORY" ]]; then
  warn "Pterodactyl directory not found: $PTERODACTYL_DIRECTORY"
  read -r -p "Create it and continue? [y/N] " answer
  [[ "$answer" =~ ^[Yy]$ ]] || fail "Cancelled."
  as_root mkdir -p "$PTERODACTYL_DIRECTORY"
fi

step "Detecting distribution"
OS_ID="unknown"; OS_LIKE=""
if [[ -r /etc/os-release ]]; then . /etc/os-release; OS_ID="${ID:-unknown}"; OS_LIKE="${ID_LIKE:-}"; fi
PKG=""
for candidate in apt-get dnf yum pacman zypper apk; do
  if command_exists "$candidate"; then PKG="${candidate%-get}"; break; fi
done
info "Distribution: $OS_ID"
info "Package manager: ${PKG:-unknown}"
[[ -n "$PKG" ]] || fail "No supported package manager detected."

step "Installing system dependencies"
case "$PKG" in
  apt) run "APT update" as_root apt-get update -y; run "Installing base packages" as_root apt-get install -y ca-certificates curl git gnupg unzip wget zip ;;
  dnf) run "Installing base packages" as_root dnf install -y ca-certificates curl git gnupg2 unzip wget zip ;;
  yum) run "Installing base packages" as_root yum install -y ca-certificates curl git gnupg2 unzip wget zip ;;
  pacman) run "Installing base packages" as_root pacman -Sy --noconfirm ca-certificates curl git gnupg unzip wget zip ;;
  zypper) run "Refreshing repositories" as_root zypper --non-interactive refresh; run "Installing base packages" as_root zypper --non-interactive install ca-certificates curl git gpg2 unzip wget zip ;;
  apk) run "Installing base packages" as_root apk add --no-cache ca-certificates curl git gnupg unzip wget zip bash ;;
esac

step "Preparing Node.js $NODE_MAJOR"
NODE_OK=0
if command_exists node && [[ "$(node --version)" =~ ^v22\. ]]; then NODE_OK=1; ok "Node.js $(node --version) already installed."; fi
if [[ $NODE_OK -eq 0 ]]; then
  case "$PKG" in
    apt)
      run "Installing NodeSource key" bash -c 'tmp=$(mktemp); curl -fsSL https://deb.nodesource.com/gpgkey/nodesource-repo.gpg.key -o "$tmp"; gpg --dearmor < "$tmp" | sudo tee /etc/apt/keyrings/nodesource.gpg >/dev/null; rm -f "$tmp"'
      as_root bash -c 'echo "deb [signed-by=/etc/apt/keyrings/nodesource.gpg] https://deb.nodesource.com/node_22.x nodistro main" > /etc/apt/sources.list.d/nodesource.list'
      run "Updating NodeSource repository" as_root apt-get update -y
      run "Installing Node.js 22" as_root apt-get install -y nodejs
      ;;
    dnf) run "Installing Node.js 22" bash -c 'curl -fsSL https://rpm.nodesource.com/setup_22.x | sudo -E bash - && sudo dnf install -y nodejs' ;;
    yum) run "Installing Node.js 22" bash -c 'curl -fsSL https://rpm.nodesource.com/setup_22.x | sudo -E bash - && sudo yum install -y nodejs' ;;
    pacman) run "Installing repository Node.js" as_root pacman -S --noconfirm nodejs npm ;;
    zypper) run "Installing repository Node.js" as_root zypper --non-interactive install nodejs npm ;;
    apk) run "Installing repository Node.js" as_root apk add --no-cache nodejs npm ;;
    *) fail "Unsupported package manager for Node.js." ;;
  esac
fi
command_exists node || fail "Node.js installation failed."
command_exists npm || fail "npm installation failed."
info "Node.js: $(node --version)"
info "npm: $(npm --version)"

step "Preparing Yarn"
if command_exists yarn; then ok "Yarn $(yarn --version) already installed."; else run "Installing Yarn" npm install -g yarn; fi
command_exists yarn || fail "Yarn installation failed."

step "Downloading Blueprint"
TMP_DIR="$(mktemp -d -t rootsunnylab-blueprint.XXXXXX)"
trap 'rm -rf "$TMP_DIR"' EXIT
run "Downloading latest Blueprint release" curl -fL --retry 3 --retry-delay 1 "$BLUEPRINT_RELEASE_URL" -o "$TMP_DIR/release.zip"
[[ -s "$TMP_DIR/release.zip" ]] || fail "Downloaded release is empty."

step "Installing Blueprint"
run "Extracting Blueprint" as_root unzip -o "$TMP_DIR/release.zip" -d "$PTERODACTYL_DIRECTORY"

step "Configuring Blueprint"
BLUEPRINT_RC="$PTERODACTYL_DIRECTORY/.blueprintrc"
WEBUSER="${WEBUSER:-www-data}"
OWNERSHIP="${OWNERSHIP:-www-data:www-data}"
USERSHELL="${USERSHELL:-/bin/bash}"
if ! id "$WEBUSER" >/dev/null 2>&1; then
  for candidate in www-data nginx apache; do
    if id "$candidate" >/dev/null 2>&1; then WEBUSER="$candidate"; OWNERSHIP="$candidate:$candidate"; break; fi
  done
fi
as_root tee "$BLUEPRINT_RC" >/dev/null <<EOF
WEBUSER="$WEBUSER";
OWNERSHIP="$OWNERSHIP";
USERSHELL="$USERSHELL";
EOF
ok "Created $BLUEPRINT_RC"

step "Installing Pterodactyl dependencies"
cd "$PTERODACTYL_DIRECTORY"
run "Running yarn install" yarn install

step "Finalizing"
if id "$WEBUSER" >/dev/null 2>&1; then run "Applying ownership" as_root chown -R "$OWNERSHIP" "$PTERODACTYL_DIRECTORY"; else warn "Web user $WEBUSER not found; ownership unchanged."; fi
[[ -f "$PTERODACTYL_DIRECTORY/blueprint.sh" ]] && run "Making blueprint.sh executable" as_root chmod +x "$PTERODACTYL_DIRECTORY/blueprint.sh" || warn "release.zip did not contain blueprint.sh at the expected path."

printf '\n%s╭──────────────────────────────────────────────────────────╮%s\n' "$GREEN" "$RESET"
printf '%s│%s  %sROOTSUNNYLAB • BLUEPRINT INSTALL COMPLETE%s          %s│%s\n' "$GREEN" "$RESET" "$BOLD" "$RESET" "$GREEN" "$RESET"
printf '%s│%s  Pterodactyl: %s\n' "$GREEN" "$RESET" "$PTERODACTYL_DIRECTORY"
printf '%s│%s  Node.js:     %s\n' "$GREEN" "$RESET" "$(node --version)"
printf '%s│%s  Yarn:        %s\n' "$GREEN" "$RESET" "$(yarn --version)"
printf '%s╰──────────────────────────────────────────────────────────╯%s\n' "$GREEN" "$RESET"
printf '\n%sROOTSUNNYLAB watermark • Pterodactyl Blueprint Installer%s\n\n' "$DIM" "$RESET"

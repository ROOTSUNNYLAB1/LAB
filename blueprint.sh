#!/usr/bin/env bash
# ROOTSUNNYLAB • Pterodactyl Blueprint Manager
# Safe, distro-aware Blueprint installer with a full Blueprint removal + Pterodactyl restore flow.
# Sources: Blueprint install/remove/update guides and Pterodactyl panel update guide.

set -Eeuo pipefail
IFS=$'\n\t'

VERSION="2.1.0"
PTERODACTYL_DIRECTORY="${PTERODACTYL_DIRECTORY:-/var/www/pterodactyl}"
BLUEPRINT_RELEASE_URL="https://github.com/BlueprintFramework/framework/releases/latest/download/release.zip"
PTERODACTYL_RELEASE_URL="https://github.com/pterodactyl/panel/releases/latest/download/panel.tar.gz"
NODE_MAJOR="22"
LOG_FILE="/var/log/rootsunnylab-blueprint.log"
BACKUP_ROOT="/var/backups/rootsunnylab-blueprint"

if [[ -t 1 ]]; then
  BOLD='\033[1m'; DIM='\033[2m'; RESET='\033[0m'; GRAY='\033[90m'; WHITE='\033[97m'
  GREEN='\033[92m'; YELLOW='\033[93m'; RED='\033[91m'; CYAN='\033[96m'
else
  BOLD=''; DIM=''; RESET=''; GRAY=''; WHITE=''; GREEN=''; YELLOW=''; RED=''; CYAN=''
fi

command_exists(){ command -v "$1" >/dev/null 2>&1; }
as_root(){ [[ $EUID -eq 0 ]] && "$@" || sudo "$@"; }
log(){ printf '[%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >> "$LOG_FILE" 2>/dev/null || true; }
info(){ printf '%s│%s %s\n' "$GRAY" "$RESET" "$*"; }
step(){ printf '\n%s◆%s %s%s%s\n' "$WHITE" "$RESET" "$BOLD" "$*" "$RESET"; log "STEP: $*"; }
ok(){ printf '%s✓%s %s\n' "$GREEN" "$RESET" "$*"; log "OK: $*"; }
warn(){ printf '%s!%s %s\n' "$YELLOW" "$RESET" "$*"; log "WARN: $*"; }
fail(){ log "ERROR: $*"; printf '\n%s✕ ERROR:%s %s\n' "$RED" "$RESET" "$*" >&2; exit 1; }
confirm(){ local a; read -r -p "$1 [y/N] " a; [[ "$a" =~ ^[Yy]$ ]]; }

mkdir -p "$(dirname "$LOG_FILE")" 2>/dev/null || true
touch "$LOG_FILE" 2>/dev/null || true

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

banner(){
  clear 2>/dev/null || true
  cat <<'EOF'

██████╗  ██████╗  ██████╗ ████████╗███████╗██╗   ██╗███╗   ██╗██╗  ██╗██╗   ██╗
██╔══██╗██╔═══██╗██╔═══██╗╚══██╔══╝██╔════╝██║   ██║████╗  ██║██║  ██║╚██╗ ██╔╝
██████╔╝██║   ██║██║   ██║   ██║   ███████╗██║   ██║██╔██╗ ██║███████║ ╚████╔╝
██╔══██╗██║   ██║██║   ██║   ██║   ╚════██║██║   ██║██║╚██╗██║██╔══██║  ╚██╔╝
██║  ██║╚██████╔╝╚██████╔╝   ██║   ███████║╚██████╔╝██║ ╚████║██║  ██║   ██║
╚═╝  ╚═╝ ╚═════╝  ╚═════╝    ╚═╝   ╚══════╝ ╚═════╝ ╚═╝  ╚═══╝╚═╝  ╚═╝   ╚═╝

                 P T E R O D A C T Y L   B L U E P R I N T
                  ROOTSUNNYLAB • BLUEPRINT MANAGER
EOF
  printf '\n%sVersion %s • Safe • Animated • Distro-aware%s\n' "$DIM" "$VERSION" "$RESET"
  printf '%sROOTSUNNYLAB watermark • Pterodactyl Blueprint Installer%s\n\n' "$DIM" "$RESET"
}

preflight(){
  step "System pre-flight"
  [[ "$(uname -s)" == "Linux" ]] || fail "Linux is required."
  command_exists sudo || [[ $EUID -eq 0 ]] || fail "sudo is required when not running as root."
  [[ -r /etc/os-release ]] || fail "/etc/os-release is unavailable."
  . /etc/os-release
  OS_ID="${ID:-unknown}"; OS_LIKE="${ID_LIKE:-}"
  PKG=""
  for candidate in apt-get dnf yum pacman zypper apk; do
    if command_exists "$candidate"; then PKG="${candidate%-get}"; break; fi
  done
  [[ -n "$PKG" ]] || fail "No supported package manager detected."
  info "Distribution: $OS_ID${OS_LIKE:+ ($OS_LIKE)}"
  info "Architecture: $(uname -m)"
  info "Kernel: $(uname -r)"
  info "Package manager: $PKG"
  if [[ -d "$PTERODACTYL_DIRECTORY" ]] && command_exists df; then info "Free disk: $(df -h "$PTERODACTYL_DIRECTORY" | awk 'NR==2 {print $4}')"; fi
  if command_exists free; then info "Memory: $(free -h | awk '/Mem:/ {print $7 " available"}')"; fi
}

install_dependencies(){
  step "Installing system dependencies"
  case "$PKG" in
    apt) run "APT update" as_root apt-get update -y; run "Installing base packages" as_root apt-get install -y ca-certificates curl git gnupg unzip wget zip bash tar ;;
    dnf) run "Installing base packages" as_root dnf install -y ca-certificates curl git gnupg2 unzip wget zip bash tar ;;
    yum) run "Installing base packages" as_root yum install -y ca-certificates curl git gnupg2 unzip wget zip bash tar ;;
    pacman) run "Installing base packages" as_root pacman -Sy --noconfirm ca-certificates curl git gnupg unzip wget zip bash tar ;;
    zypper) run "Refreshing repositories" as_root zypper --non-interactive refresh; run "Installing base packages" as_root zypper --non-interactive install ca-certificates curl gpg2 unzip wget zip bash tar ;;
    apk) run "Installing base packages" as_root apk add --no-cache ca-certificates curl git gnupg unzip wget zip bash tar ;;
    *) fail "Unsupported package manager: $PKG";;
  esac
}

prepare_node(){
  step "Preparing Node.js $NODE_MAJOR"
  if command_exists node && [[ "$(node --version)" =~ ^v22\. ]]; then
    ok "Node.js $(node --version) already installed."
  else
    case "$PKG" in
      apt)
        run "Installing NodeSource key" bash -c 'tmp=$(mktemp); curl -fsSL https://deb.nodesource.com/gpgkey/nodesource-repo.gpg.key -o "$tmp"; as_root_placeholder=; gpg --dearmor < "$tmp" | sudo tee /etc/apt/keyrings/nodesource.gpg >/dev/null; rm -f "$tmp"'
        as_root mkdir -p /etc/apt/keyrings
        as_root bash -c 'echo "deb [signed-by=/etc/apt/keyrings/nodesource.gpg] https://deb.nodesource.com/node_22.x nodistro main" > /etc/apt/sources.list.d/nodesource.list'
        run "Updating NodeSource repository" as_root apt-get update -y
        run "Installing Node.js 22" as_root apt-get install -y nodejs ;;
      dnf) run "Installing Node.js 22" bash -c 'curl -fsSL https://rpm.nodesource.com/setup_22.x | sudo -E bash - && sudo dnf install -y nodejs' ;;
      yum) run "Installing Node.js 22" bash -c 'curl -fsSL https://rpm.nodesource.com/setup_22.x | sudo -E bash - && sudo yum install -y nodejs' ;;
      pacman) run "Installing Node.js and npm" as_root pacman -S --noconfirm nodejs npm ;;
      zypper) run "Installing Node.js and npm" as_root zypper --non-interactive install nodejs npm ;;
      apk) run "Installing Node.js and npm" as_root apk add --no-cache nodejs npm ;;
      *) fail "Unsupported package manager for Node.js.";;
    esac
  fi
  command_exists node || fail "Node.js installation failed."
  command_exists npm || fail "npm installation failed."
  if command_exists yarn; then ok "Yarn $(yarn --version) already installed."; else run "Installing Yarn" npm install -g yarn; fi
}

blueprint_installed(){ [[ -x "$PTERODACTYL_DIRECTORY/blueprint.sh" || -d "$PTERODACTYL_DIRECTORY/.blueprint" || -f "$PTERODACTYL_DIRECTORY/.blueprintrc" || -x /usr/local/bin/blueprint ]]; }

configure_blueprint(){
  step "Configuring Blueprint"
  local rc="$PTERODACTYL_DIRECTORY/.blueprintrc"
  WEBUSER="${WEBUSER:-www-data}"
  OWNERSHIP="${OWNERSHIP:-www-data:www-data}"
  USERSHELL="${USERSHELL:-/bin/bash}"
  for candidate in www-data nginx apache nobody; do
    if id "$candidate" >/dev/null 2>&1; then
      if [[ "$WEBUSER" == "www-data" && "$candidate" != "www-data" ]]; then WEBUSER="$candidate"; OWNERSHIP="$candidate:$candidate"; fi
      break
    fi
  done
  as_root tee "$rc" >/dev/null <<EOF
WEBUSER="$WEBUSER";
OWNERSHIP="$OWNERSHIP";
USERSHELL="$USERSHELL";
EOF
  ok "Created $rc"
}

install_blueprint(){
  preflight
  [[ -d "$PTERODACTYL_DIRECTORY" ]] || as_root mkdir -p "$PTERODACTYL_DIRECTORY"
  if blueprint_installed; then warn "Blueprint appears to already be installed."; confirm "Continue with installation/refresh?" || return; fi
  install_dependencies
  prepare_node
  local tmp_dir; tmp_dir="$(mktemp -d -t rootsunnylab-blueprint.XXXXXX)"
  trap 'rm -rf "$tmp_dir"' RETURN
  run "Downloading latest Blueprint release" curl -fL --retry 3 --retry-delay 1 "$BLUEPRINT_RELEASE_URL" -o "$tmp_dir/release.zip"
  [[ -s "$tmp_dir/release.zip" ]] || fail "Downloaded release is empty."
  run "Extracting Blueprint" as_root unzip -o "$tmp_dir/release.zip" -d "$PTERODACTYL_DIRECTORY"
  configure_blueprint
  cd "$PTERODACTYL_DIRECTORY"
  run "Installing Node dependencies" yarn install
  [[ ! -f "$PTERODACTYL_DIRECTORY/blueprint.sh" ]] || run "Making blueprint.sh executable" as_root chmod +x "$PTERODACTYL_DIRECTORY/blueprint.sh"
  success_box "Blueprint installation complete"
}

update_blueprint(){
  preflight
  command_exists blueprint || [[ -x "$PTERODACTYL_DIRECTORY/blueprint.sh" ]] || fail "Blueprint command was not found. Install Blueprint first."
  cd "$PTERODACTYL_DIRECTORY"
  printf '\n%sUpdate Blueprint%s\n\n' "$BOLD" "$RESET"
  printf '  1  Latest stable release\n  2  Latest GitHub commit (development)\n  3  Custom Blueprint fork\n  0  Back\n\n'
  read -r -p 'Select [0-3]: ' choice
  case "$choice" in
    1) run "Updating Blueprint to latest stable release" blueprint -upgrade ;;
    2) warn "Latest commit is development-only and may break."; confirm "Continue?" || return; run "Updating Blueprint from latest commit" blueprint -upgrade remote ;;
    3) read -r -p 'GitHub repository (organization/repository): ' remote; [[ "$remote" =~ ^[^/]+/[^/]+$ ]] || fail "Invalid repository format."; run "Updating Blueprint from custom fork" blueprint -upgrade remote "$remote" ;;
    0) return;;
    *) warn "Invalid selection."; return;;
  esac
  success_box "Blueprint update complete"
}

reinstall_blueprint(){
  preflight
  warn "Reinstall refreshes Blueprint files and keeps your panel database and .env."
  confirm "Continue with Blueprint reinstall?" || return
  install_blueprint
}

repair_installation(){
  preflight
  step "Blueprint diagnostics"
  blueprint_installed && ok "Blueprint files detected." || warn "Blueprint files not detected."
  command_exists node && ok "Node.js: $(node --version)" || warn "Node.js missing."
  command_exists npm && ok "npm: $(npm --version)" || warn "npm missing."
  command_exists yarn && ok "Yarn: $(yarn --version)" || warn "Yarn missing."
  [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]] && ok ".blueprintrc exists." || warn ".blueprintrc missing."
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] && ok ".env exists." || warn ".env missing."
  command_exists php && [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]] && ok "Pterodactyl artisan detected." || warn "PHP/artisan not detected."
  if confirm "Repair dependencies and Blueprint configuration now?"; then
    install_dependencies
    prepare_node
    configure_blueprint
    cd "$PTERODACTYL_DIRECTORY"
    run "Reinstalling Node dependencies" yarn install
    [[ ! -f "$PTERODACTYL_DIRECTORY/blueprint.sh" ]] || run "Restoring executable permission" as_root chmod +x "$PTERODACTYL_DIRECTORY/blueprint.sh"
    success_box "Repair complete"
  fi
}

check_system(){
  step "ROOTSUNNYLAB System Doctor"
  printf 'Pterodactyl: %s\n' "$PTERODACTYL_DIRECTORY"
  [[ -r /etc/os-release ]] && . /etc/os-release && printf 'OS: %s %s\n' "${PRETTY_NAME:-$ID}" "${VERSION_ID:-}"
  printf 'Kernel: %s\nArchitecture: %s\n' "$(uname -r)" "$(uname -m)"
  command_exists php && printf 'PHP: %s\n' "$(php -v | head -1)" || printf 'PHP: missing\n'
  command_exists composer && printf 'Composer: %s\n' "$(composer --version | head -1)" || printf 'Composer: missing\n'
  command_exists node && printf 'Node.js: %s\n' "$(node --version)" || printf 'Node.js: missing\n'
  command_exists yarn && printf 'Yarn: %s\n' "$(yarn --version)" || printf 'Yarn: missing\n'
  command_exists blueprint && printf 'Blueprint: available\n' || printf 'Blueprint: command not in PATH\n'
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] && ok ".env present" || warn ".env missing"
  [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]] && ok ".blueprintrc present" || warn ".blueprintrc missing"
  command_exists df && printf 'Disk free: %s\n' "$(df -h "$PTERODACTYL_DIRECTORY" 2>/dev/null | awk 'NR==2 {print $4}')"
  command_exists free && printf 'RAM available: %s\n' "$(free -h | awk '/Mem:/ {print $7}')"
  printf '\n%sLog:%s %s\n' "$DIM" "$RESET" "$LOG_FILE"
}

show_configuration(){
  step "Configuration"
  printf 'Pterodactyl directory : %s\nBlueprint release URL : %s\nPterodactyl release URL: %s\nBackup directory      : %s\nLog file              : %s\n' "$PTERODACTYL_DIRECTORY" "$BLUEPRINT_RELEASE_URL" "$PTERODACTYL_RELEASE_URL" "$BACKUP_ROOT" "$LOG_FILE"
  if [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]]; then printf '\n%s.blueprintrc%s\n' "$BOLD" "$RESET"; cat "$PTERODACTYL_DIRECTORY/.blueprintrc"; fi
}

backup_panel(){
  step "Full Pterodactyl backup"
  [[ -d "$PTERODACTYL_DIRECTORY" ]] || fail "Pterodactyl directory does not exist."
  local stamp dir; stamp="$(date +%Y%m%d-%H%M%S)"; dir="$BACKUP_ROOT/$stamp"
  as_root mkdir -p "$dir"
  run "Backing up entire Pterodactyl directory" as_root tar -czf "$dir/pterodactyl-webserver.tar.gz" -C "$(dirname "$PTERODACTYL_DIRECTORY")" "$(basename "$PTERODACTYL_DIRECTORY")"
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] && run "Saving .env separately" as_root cp -a "$PTERODACTYL_DIRECTORY/.env" "$dir/.env"
  [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]] && run "Saving .blueprintrc separately" as_root cp -a "$PTERODACTYL_DIRECTORY/.blueprintrc" "$dir/.blueprintrc"
  printf '%sBackup created:%s %s\n' "$GREEN" "$RESET" "$dir"
  printf '%sKeep this backup until the restored panel has been verified.%s\n' "$YELLOW" "$RESET"
}

restore_pterodactyl_after_blueprint(){
  step "Restoring latest Pterodactyl panel"
  command_exists php || fail "PHP is required to restore Pterodactyl."
  command_exists composer || fail "Composer is required to restore Pterodactyl."
  command_exists curl || fail "curl is required to restore Pterodactyl."
  command_exists tar || fail "tar is required to restore Pterodactyl."
  local work env_backup archive
  work="$(mktemp -d -t rootsunnylab-panel-restore.XXXXXX)"
  env_backup="$work/.env"
  archive="$work/panel.tar.gz"
  trap 'if [[ "${RESTORE_MAINTENANCE:-0}" == "1" ]] && [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]] && command -v php >/dev/null 2>&1; then cd "$PTERODACTYL_DIRECTORY" 2>/dev/null || true; php artisan up >/dev/null 2>&1 || true; fi; rm -rf "$work"' RETURN

  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] || fail ".env disappeared before restore. Aborting to protect APP_KEY/data."
  run "Staging .env backup" cp -a "$PTERODACTYL_DIRECTORY/.env" "$env_backup"

  if [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]]; then
    run "Entering maintenance mode" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan down"
    RESTORE_MAINTENANCE=1
  fi

  # Blueprint's official removal procedure wipes the panel web files, then
  # restores Pterodactyl from its latest panel archive. We do the same, but
  # preserve the environment file outside the directory during the wipe.
  run "Removing old Pterodactyl web files" bash -c "find '$PTERODACTYL_DIRECTORY' -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +"
  run "Downloading latest Pterodactyl release" curl -fL --retry 3 --retry-delay 1 "$PTERODACTYL_RELEASE_URL" -o "$archive"
  [[ -s "$archive" ]] || fail "Pterodactyl release archive is empty."
  run "Extracting latest Pterodactyl files" tar -xzvf "$archive" -C "$PTERODACTYL_DIRECTORY"
  run "Restoring original .env" cp -a "$env_backup" "$PTERODACTYL_DIRECTORY/.env"
  run "Fixing storage and cache permissions" bash -c "cd '$PTERODACTYL_DIRECTORY' && chmod -R 755 storage/* bootstrap/cache"
  run "Installing Pterodactyl dependencies" bash -c "cd '$PTERODACTYL_DIRECTORY' && COMPOSER_ALLOW_SUPERUSER=1 composer install --no-dev --optimize-autoloader"
  run "Clearing compiled view cache" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan view:clear"
  run "Clearing config cache" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan config:clear"
  run "Updating database schema" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan migrate --seed --force"

  local owner="www-data:www-data"
  if id nginx >/dev/null 2>&1 && [[ "$OS_ID" =~ ^(rhel|rocky|almalinux|centos)$ ]]; then owner="nginx:nginx";
  elif id apache >/dev/null 2>&1 && [[ "$OS_ID" =~ ^(rhel|rocky|almalinux|centos)$ ]]; then owner="apache:apache";
  elif id nginx >/dev/null 2>&1 && ! id www-data >/dev/null 2>&1; then owner="nginx:nginx";
  elif id caddy >/dev/null 2>&1 && ! id www-data >/dev/null 2>&1; then owner="caddy:caddy"; fi
  run "Setting Pterodactyl ownership" as_root chown -R "$owner" "$PTERODACTYL_DIRECTORY"
  run "Restarting queue workers" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan queue:restart"
  run "Exiting maintenance mode" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan up"
  RESTORE_MAINTENANCE=0
  printf '%sOriginal .env restored; APP_KEY and panel environment were preserved.%s\n' "$GREEN" "$RESET"
  printf '%sLatest Pterodactyl files are now in the default directory: %s%s\n' "$GREEN" "$PTERODACTYL_DIRECTORY" "$RESET"
}

uninstall_blueprint(){
  preflight
  [[ -d "$PTERODACTYL_DIRECTORY" ]] || fail "Pterodactyl directory does not exist."
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] || fail "No .env found. Refusing to risk panel data."
  step "Blueprint uninstall + Pterodactyl restoration"
  warn "This is intentionally destructive: Blueprint's removal guide says Blueprint and its extensions modify the panel web files, so the panel files are wiped and then restored from an official Pterodactyl release."
  warn "The full webserver directory will be backed up first. The database is NOT dumped by this script. Keep your normal database backup too."
  printf '\n%sSafety checks:%s\n' "$BOLD" "$RESET"
  printf '  • Full web directory backup: %s\n' "$BACKUP_ROOT"
  printf '  • .env / APP_KEY backup: YES\n'
  printf '  • Latest Pterodactyl release: YES\n'
  printf '  • Composer + cache + migrations + permissions + queue: YES\n'
  printf '  • Blueprint update command: NO (this is an uninstall)\n\n'
  confirm "Create the full backup and continue?" || return
  backup_panel
  printf '\n%sFINAL WARNING:%s the current Pterodactyl web files will be removed and replaced by the latest official panel release. Your backed-up .env will be restored automatically.\n' "$RED" "$RESET"
  printf '%sType UNINSTALL to continue:%s ' "$BOLD" "$RESET"
  read -r phrase
  [[ "$phrase" == "UNINSTALL" ]] || { warn "Cancelled. Nothing was removed."; return; }
  restore_pterodactyl_after_blueprint
  success_box "Blueprint removed • Pterodactyl restored"
  printf '\n%sNext:%s verify the panel in your browser, then reinstall Blueprint only if you want it again.\n' "$CYAN" "$RESET"
}

dry_run(){
  step "Dry Run / Preview"
  printf 'No files will be changed.\n\n'
  printf 'Uninstall preview:\n'
  printf '  1. Full backup of %s\n' "$PTERODACTYL_DIRECTORY"
  printf '  2. Backup .env / APP_KEY separately\n'
  printf '  3. Enter Pterodactyl maintenance mode\n'
  printf '  4. Remove old panel web files + Blueprint files\n'
  printf '  5. Download latest Pterodactyl panel archive\n'
  printf '  6. Restore .env\n'
  printf '  7. Composer install, cache clear, migrations\n'
  printf '  8. Restore ownership, restart queue, exit maintenance mode\n'
  printf '\n%sPreview complete. No changes were made.%s\n' "$GREEN" "$RESET"
}

menu(){
  while true; do
    banner
    cat <<'EOF'
╭──────────────────────────────────────────────────────────╮
│ ROOTSUNNYLAB • BLUEPRINT INSTALLER                       │
├──────────────────────────────────────────────────────────┤
│                                                          │
│  1  Install Blueprint                                    │
│  2  Update Blueprint                                     │
│  3  Reinstall Blueprint                                  │
│  4  Repair Installation                                  │
│  5  Check System / Doctor                                │
│  6  Show Configuration                                   │
│  7  Uninstall Blueprint + Restore Pterodactyl            │
│  8  Full Backup                                          │
│  9  Dry Run / Preview                                    │
│ 10  View Installer Log                                   │
│  0  Exit                                                 │
│                                                          │
╰──────────────────────────────────────────────────────────╯
EOF
    printf '\n%sPterodactyl:%s %s\n\n' "$DIM" "$RESET" "$PTERODACTYL_DIRECTORY"
    read -r -p 'Select an option [0-10]: ' choice
    case "$choice" in
      1) install_blueprint ;;
      2) update_blueprint ;;
      3) reinstall_blueprint ;;
      4) repair_installation ;;
      5) check_system ;;
      6) show_configuration ;;
      7) uninstall_blueprint ;;
      8) backup_panel ;;
      9) dry_run ;;
      10) if [[ -f "$LOG_FILE" ]]; then tail -n 100 "$LOG_FILE"; else warn "No log yet."; fi ;;
      0) printf '\n%sROOTSUNNYLAB • Goodbye!%s\n' "$DIM" "$RESET"; exit 0 ;;
      *) warn "Invalid selection." ;;
    esac
    printf '\n'; read -r -p 'Press Enter to return to menu...' _
  done
}

case "${1:-}" in
  --install) install_blueprint ;;
  --update) update_blueprint ;;
  --reinstall) reinstall_blueprint ;;
  --repair) repair_installation ;;
  --doctor) check_system ;;
  --config) show_configuration ;;
  --uninstall) uninstall_blueprint ;;
  --backup) backup_panel ;;
  --dry-run) dry_run ;;
  --version) printf '%s\n' "$VERSION" ;;
  --help|-h)
    cat <<EOF
ROOTSUNNYLAB Blueprint Manager $VERSION

Usage: $0 [option]
  --install       Install Blueprint
  --update        Update Blueprint only
  --reinstall     Reinstall Blueprint
  --repair        Diagnose and repair Blueprint
  --doctor        Run system diagnostics
  --config        Show configuration
  --uninstall     Backup, remove Blueprint, restore latest Pterodactyl
  --backup        Full Pterodactyl web-directory backup
  --dry-run       Preview the uninstall workflow without changes
  --version       Show version
  --help          Show this help
EOF
    ;;
  *) menu ;;
esac

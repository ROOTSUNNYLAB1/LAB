#!/usr/bin/env bash
# ROOTSUNNYLAB • Pterodactyl Blueprint Manager
# Safe, distro-aware, animated, interactive Blueprint installer/manager.
# Blueprint docs: https://blueprint.zip/guides/admin/install
# Blueprint releases: https://github.com/BlueprintFramework/framework/releases/latest

set -Eeuo pipefail
IFS=$'\n\t'

VERSION="2.0.0"
PTERODACTYL_DIRECTORY="${PTERODACTYL_DIRECTORY:-/var/www/pterodactyl}"
BLUEPRINT_RELEASE_URL="https://github.com/BlueprintFramework/framework/releases/latest/download/release.zip"
NODE_MAJOR="22"
LOG_DIR="/var/log"
LOG_FILE="$LOG_DIR/rootsunnylab-blueprint.log"
BACKUP_ROOT="/var/backups/rootsunnylab-blueprint"

if [[ -t 1 ]]; then
  BOLD='\033[1m'; DIM='\033[2m'; RESET='\033[0m'; WHITE='\033[97m'; GRAY='\033[90m'
  GREEN='\033[92m'; YELLOW='\033[93m'; RED='\033[91m'; CYAN='\033[96m'; BLUE='\033[94m'
else
  BOLD=''; DIM=''; RESET=''; WHITE=''; GRAY=''; GREEN=''; YELLOW=''; RED=''; CYAN=''; BLUE=''
fi

mkdir_log(){
  if [[ $EUID -eq 0 ]]; then mkdir -p "$LOG_DIR" 2>/dev/null || true; touch "$LOG_FILE" 2>/dev/null || true
  elif command -v sudo >/dev/null 2>&1; then sudo mkdir -p "$LOG_DIR" 2>/dev/null || true; sudo touch "$LOG_FILE" 2>/dev/null || true; fi
}
mkdir_log
log(){ printf '[%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >> "$LOG_FILE" 2>/dev/null || true; }
fail(){ log "ERROR: $*"; printf '\n%s✕ ERROR:%s %s\n' "$RED" "$RESET" "$*" >&2; exit 1; }
info(){ printf '%s│%s %s\n' "$GRAY" "$RESET" "$*"; }
step(){ printf '\n%s◆%s %s%s%s\n' "$WHITE" "$RESET" "$BOLD" "$*" "$RESET"; log "STEP: $*"; }
ok(){ printf '%s✓%s %s\n' "$GREEN" "$RESET" "$*"; log "OK: $*"; }
warn(){ printf '%s!%s %s\n' "$YELLOW" "$RESET" "$*"; log "WARN: $*"; }
command_exists(){ command -v "$1" >/dev/null 2>&1; }
as_root(){ [[ $EUID -eq 0 ]] && "$@" || sudo "$@"; }
confirm(){ local answer; read -r -p "$1 [y/N] " answer; [[ "$answer" =~ ^[Yy]$ ]]; }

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
  if [[ -r /etc/os-release ]]; then . /etc/os-release; else fail "/etc/os-release is unavailable."; fi
  OS_ID="${ID:-unknown}"; OS_LIKE="${ID_LIKE:-}"
  PKG=""
  for candidate in apt-get dnf yum pacman zypper apk; do
    if command_exists "$candidate"; then PKG="${candidate%-get}"; break; fi
  done
  info "Distribution: $OS_ID${OS_LIKE:+ ($OS_LIKE)}"
  info "Architecture: $(uname -m)"
  info "Kernel: $(uname -r)"
  info "Package manager: ${PKG:-unknown}"
  [[ -n "$PKG" ]] || fail "No supported package manager detected."
  if [[ ! -d "$PTERODACTYL_DIRECTORY" ]]; then
    warn "Pterodactyl directory not found: $PTERODACTYL_DIRECTORY"
    confirm "Create it?" || fail "Cancelled."
    as_root mkdir -p "$PTERODACTYL_DIRECTORY"
  fi
  if command_exists df; then info "Free disk: $(df -h "$PTERODACTYL_DIRECTORY" | awk 'NR==2 {print $4}')"; fi
  if command_exists free; then info "Memory: $(free -h | awk '/Mem:/ {print $7 " available"}')"; fi
}

install_dependencies(){
  step "Installing system dependencies"
  case "$PKG" in
    apt) run "APT update" as_root apt-get update -y; run "Installing base packages" as_root apt-get install -y ca-certificates curl git gnupg unzip wget zip bash ;;
    dnf) run "Installing base packages" as_root dnf install -y ca-certificates curl git gnupg2 unzip wget zip bash ;;
    yum) run "Installing base packages" as_root yum install -y ca-certificates curl git gnupg2 unzip wget zip bash ;;
    pacman) run "Installing base packages" as_root pacman -Sy --noconfirm ca-certificates curl git gnupg unzip wget zip bash ;;
    zypper) run "Refreshing repositories" as_root zypper --non-interactive refresh; run "Installing base packages" as_root zypper --non-interactive install ca-certificates curl git gpg2 unzip wget zip bash ;;
    apk) run "Installing base packages" as_root apk add --no-cache ca-certificates curl git gnupg unzip wget zip bash ;;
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
        run "Installing NodeSource key" bash -c 'tmp=$(mktemp); curl -fsSL https://deb.nodesource.com/gpgkey/nodesource-repo.gpg.key -o "$tmp"; gpg --dearmor < "$tmp" | sudo tee /etc/apt/keyrings/nodesource.gpg >/dev/null; rm -f "$tmp"'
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
  info "Node.js: $(node --version)"
  info "npm: $(npm --version)"
  if command_exists yarn; then ok "Yarn $(yarn --version) already installed."; else run "Installing Yarn" npm install -g yarn; fi
  command_exists yarn || fail "Yarn installation failed."
}

blueprint_installed(){ [[ -x "$PTERODACTYL_DIRECTORY/blueprint.sh" || -d "$PTERODACTYL_DIRECTORY/.blueprint" || -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]]; }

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
  info "Web user: $WEBUSER"
  info "Ownership: $OWNERSHIP"
}

install_blueprint(){
  preflight
  if blueprint_installed; then
    warn "Blueprint appears to already be installed."
    confirm "Continue with installation/refresh?" || return
  fi
  install_dependencies
  prepare_node
  step "Downloading Blueprint"
  local tmp_dir; tmp_dir="$(mktemp -d -t rootsunnylab-blueprint.XXXXXX)"
  trap 'rm -rf "$tmp_dir"' RETURN
  run "Downloading latest Blueprint release" curl -fL --retry 3 --retry-delay 1 "$BLUEPRINT_RELEASE_URL" -o "$tmp_dir/release.zip"
  [[ -s "$tmp_dir/release.zip" ]] || fail "Downloaded release is empty."
  step "Installing Blueprint"
  run "Extracting Blueprint" as_root unzip -o "$tmp_dir/release.zip" -d "$PTERODACTYL_DIRECTORY"
  configure_blueprint
  cd "$PTERODACTYL_DIRECTORY"
  run "Installing Pterodactyl dependencies" yarn install
  if [[ -f "$PTERODACTYL_DIRECTORY/blueprint.sh" ]]; then run "Making blueprint.sh executable" as_root chmod +x "$PTERODACTYL_DIRECTORY/blueprint.sh"; fi
  if id "$WEBUSER" >/dev/null 2>&1; then run "Applying ownership" as_root chown -R "$OWNERSHIP" "$PTERODACTYL_DIRECTORY"; fi
  success_box "Blueprint installation complete"
}

update_blueprint(){
  preflight
  if ! command_exists blueprint && [[ ! -x "$PTERODACTYL_DIRECTORY/blueprint.sh" ]]; then
    fail "Blueprint command was not found. Install Blueprint first."
  fi
  printf '\n%sUpdate target:%s\n' "$BOLD" "$RESET"
  printf '  1  Latest stable release\n  2  Latest GitHub commit (development)\n  3  Custom Blueprint fork\n  0  Cancel\n\n'
  read -r -p 'Select [0-3]: ' choice
  cd "$PTERODACTYL_DIRECTORY"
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
  warn "Reinstall refreshes Blueprint files but does not intentionally delete your panel database or .env."
  confirm "Continue with Blueprint reinstall?" || return
  install_blueprint
}

repair_installation(){
  preflight
  step "Blueprint diagnostics"
  if blueprint_installed; then ok "Blueprint files detected."; else warn "Blueprint files not detected."; fi
  command_exists node && ok "Node.js: $(node --version)" || warn "Node.js missing."
  command_exists npm && ok "npm: $(npm --version)" || warn "npm missing."
  command_exists yarn && ok "Yarn: $(yarn --version)" || warn "Yarn missing."
  [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]] && ok ".blueprintrc exists." || warn ".blueprintrc missing."
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] && ok ".env exists." || warn ".env not found."
  if command_exists php && [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]]; then ok "Pterodactyl artisan detected."; else warn "PHP/artisan not detected."; fi
  if confirm "Repair dependencies and configuration now?"; then
    install_dependencies
    prepare_node
    configure_blueprint
    cd "$PTERODACTYL_DIRECTORY"
    run "Reinstalling Node dependencies" yarn install
    if [[ -f "$PTERODACTYL_DIRECTORY/blueprint.sh" ]]; then run "Restoring executable permission" as_root chmod +x "$PTERODACTYL_DIRECTORY/blueprint.sh"; fi
    success_box "Repair complete"
  fi
}

check_system(){
  step "ROOTSUNNYLAB System Doctor"
  printf '%sPterodactyl:%s %s\n' "$BOLD" "$RESET" "$PTERODACTYL_DIRECTORY"
  if [[ -r /etc/os-release ]]; then . /etc/os-release; printf 'OS: %s %s\n' "${PRETTY_NAME:-$ID}" "${VERSION_ID:-}"; fi
  printf 'Kernel: %s\n' "$(uname -r)"
  printf 'Architecture: %s\n' "$(uname -m)"
  command_exists php && printf 'PHP: %s\n' "$(php -v | head -1)" || printf 'PHP: missing\n'
  command_exists composer && printf 'Composer: %s\n' "$(composer --version | head -1)" || printf 'Composer: missing\n'
  command_exists node && printf 'Node.js: %s\n' "$(node --version)" || printf 'Node.js: missing\n'
  command_exists npm && printf 'npm: %s\n' "$(npm --version)" || printf 'npm: missing\n'
  command_exists yarn && printf 'Yarn: %s\n' "$(yarn --version)" || printf 'Yarn: missing\n'
  command_exists blueprint && printf 'Blueprint: available (%s)\n' "$(blueprint --version 2>/dev/null || true)" || printf 'Blueprint: command not in PATH\n'
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] && ok ".env present" || warn ".env missing"
  [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]] && ok ".blueprintrc present" || warn ".blueprintrc missing"
  if command_exists df; then printf 'Disk free: %s\n' "$(df -h "$PTERODACTYL_DIRECTORY" 2>/dev/null | awk 'NR==2 {print $4}')"; fi
  if command_exists free; then printf 'RAM available: %s\n' "$(free -h | awk '/Mem:/ {print $7}')"; fi
  printf '\n%sLog:%s %s\n' "$DIM" "$RESET" "$LOG_FILE"
}

show_configuration(){
  step "Configuration"
  printf 'Pterodactyl directory : %s\n' "$PTERODACTYL_DIRECTORY"
  printf 'Blueprint release URL : %s\n' "$BLUEPRINT_RELEASE_URL"
  printf 'Node.js major         : %s\n' "$NODE_MAJOR"
  printf 'Blueprint rc          : %s\n' "$PTERODACTYL_DIRECTORY/.blueprintrc"
  printf 'Log file              : %s\n' "$LOG_FILE"
  printf 'Backup directory      : %s\n' "$BACKUP_ROOT"
  if [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]]; then
    printf '\n%s.blueprintrc%s\n' "$BOLD" "$RESET"
    cat "$PTERODACTYL_DIRECTORY/.blueprintrc"
  fi
}

backup_before_uninstall(){
  step "Backup before uninstall"
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] || fail "No .env found. The official removal guide warns that losing APP_KEY can lose panel data. Refusing to continue without an explicit backup source."
  local stamp; stamp="$(date +%Y%m%d-%H%M%S)"
  local dir="$BACKUP_ROOT/$stamp"
  as_root mkdir -p "$dir"
  run "Backing up .env" as_root cp -a "$PTERODACTYL_DIRECTORY/.env" "$dir/.env"
  if [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]]; then run "Backing up .blueprintrc" as_root cp -a "$PTERODACTYL_DIRECTORY/.blueprintrc" "$dir/.blueprintrc"; fi
  printf '%sBackup created:%s %s\n' "$GREEN" "$RESET" "$dir"
}

uninstall_blueprint(){
  preflight
  step "Blueprint uninstall"
  warn "Blueprint modifies the Pterodactyl web directory. The upstream removal guide says the panel directory is wiped and then Pterodactyl is restored from an official update."
  warn "This is destructive. Do NOT continue unless you have a complete Pterodactyl backup and know how you will restore the panel."
  [[ -f "$PTERODACTYL_DIRECTORY/.env" ]] || fail "Refusing: .env is missing."
  backup_before_uninstall
  printf '\n%sThe following action can remove Pterodactyl web files:%s\n' "$RED" "$RESET"
  printf '  Directory: %s\n' "$PTERODACTYL_DIRECTORY"
  printf '  Blueprint: .blueprint, .blueprintrc, /usr/local/bin/blueprint\n\n'
  printf '%sType REMOVE to continue:%s ' "$BOLD" "$RESET"
  read -r phrase
  [[ "$phrase" == "REMOVE" ]] || { warn "Cancelled."; return; }
  if command_exists php && [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]]; then
    run "Entering Pterodactyl maintenance mode" bash -c "cd '$PTERODACTYL_DIRECTORY' && php artisan down"
  else
    warn "PHP artisan not available; maintenance mode could not be entered."
    confirm "Continue anyway?" || return
  fi
  # Safer equivalent of the upstream removal intent: remove Blueprint-specific
  # files and directories only. Never blindly wipe the entire Pterodactyl tree.
  if [[ -d "$PTERODACTYL_DIRECTORY/.blueprint" ]]; then run "Removing .blueprint" as_root rm -rf "$PTERODACTYL_DIRECTORY/.blueprint"; fi
  if [[ -f "$PTERODACTYL_DIRECTORY/.blueprintrc" ]]; then run "Removing .blueprintrc" as_root rm -f "$PTERODACTYL_DIRECTORY/.blueprintrc"; fi
  if [[ -f /usr/local/bin/blueprint ]]; then run "Removing Blueprint command" as_root rm -f /usr/local/bin/blueprint; fi
  warn "Blueprint files removed. Pterodactyl itself was NOT wiped by this manager. Restore/update the panel using the official Pterodactyl procedure."
  success_box "Blueprint uninstall steps complete"
}

update_pterodactyl(){
  preflight
  command_exists php || fail "PHP is required."
  command_exists composer || fail "Composer is required."
  [[ -f "$PTERODACTYL_DIRECTORY/artisan" ]] || fail "Pterodactyl artisan file not found."
  warn "This updates Pterodactyl itself, not just Blueprint. Review your backups before proceeding."
  confirm "Put panel in maintenance mode and update Pterodactyl?" || return
  cd "$PTERODACTYL_DIRECTORY"
  run "Entering maintenance mode" php artisan down
  local archive; archive="$(mktemp)"
  trap 'rm -f "$archive"' RETURN
  run "Downloading latest Pterodactyl panel" curl -fL --retry 3 https://github.com/pterodactyl/panel/releases/latest/download/panel.tar.gz -o "$archive"
  run "Extracting Pterodactyl update" tar -xzvf "$archive" -C "$PTERODACTYL_DIRECTORY"
  run "Fixing storage/cache permissions" chmod -R 755 storage/* bootstrap/cache
  run "Updating Composer dependencies" composer install --no-dev --optimize-autoloader
  run "Clearing view cache" php artisan view:clear
  run "Clearing config cache" php artisan config:clear
  run "Running database migrations" php artisan migrate --seed --force
  local owner="www-data:www-data"
  if id nginx >/dev/null 2>&1 && [[ "$OS_ID" == "centos" || "$OS_ID" == "rhel" || "$OS_ID" == "rocky" || "$OS_ID" == "almalinux" ]]; then owner="nginx:nginx"; elif id apache >/dev/null 2>&1 && [[ "$OS_ID" == "centos" || "$OS_ID" == "rhel" || "$OS_ID" == "rocky" || "$OS_ID" == "almalinux" ]]; then owner="apache:apache"; elif id nginx >/dev/null 2>&1 && ! id www-data >/dev/null 2>&1; then owner="nginx:nginx"; fi
  run "Setting Pterodactyl ownership" chown -R "$owner" "$PTERODACTYL_DIRECTORY/"
  run "Restarting queue workers" php artisan queue:restart
  run "Exiting maintenance mode" php artisan up
  success_box "Pterodactyl update complete"
}

success_box(){
  printf '\n%s╭──────────────────────────────────────────────────────────╮%s\n' "$GREEN" "$RESET"
  printf '%s│%s  %sROOTSUNNYLAB • %s%s                         %s│%s\n' "$GREEN" "$RESET" "$BOLD" "$*" "$RESET" "$GREEN" "$RESET"
  printf '%s╰──────────────────────────────────────────────────────────╯%s\n' "$GREEN" "$RESET"
}

menu(){
  while true; do
    banner
    cat <<'EOF'
╭──────────────────────────────────────────────────────────╮
│ ROOTSUNNYLAB • BLUEPRINT MANAGER                         │
├──────────────────────────────────────────────────────────┤
│                                                          │
│  1  Install Blueprint                                    │
│  2  Update Blueprint                                     │
│  3  Reinstall Blueprint                                  │
│  4  Repair Installation                                  │
│  5  Check System / Doctor                                │
│  6  Show Configuration                                   │
│  7  Uninstall Blueprint                                  │
│  8  Update Pterodactyl                                   │
│  9  Backup .env & Blueprint config                       │
│ 10  Dry Run / Preview                                    │
│ 11  View Installer Log                                   │
│  0  Exit                                                 │
│                                                          │
╰──────────────────────────────────────────────────────────╯
EOF
    printf '\n%sPterodactyl:%s %s\n\n' "$DIM" "$RESET" "$PTERODACTYL_DIRECTORY"
    read -r -p 'Select an option [0-11]: ' choice
    case "$choice" in
      1) install_blueprint ;;
      2) update_blueprint ;;
      3) reinstall_blueprint ;;
      4) repair_installation ;;
      5) check_system ;;
      6) show_configuration ;;
      7) uninstall_blueprint ;;
      8) update_pterodactyl ;;
      9) backup_before_uninstall ;;
      10) dry_run ;;
      11) if [[ -f "$LOG_FILE" ]]; then tail -n 80 "$LOG_FILE"; else warn "No log yet."; fi ;;
      0) printf '\n%sROOTSUNNYLAB • Goodbye!%s\n' "$DIM" "$RESET"; exit 0 ;;
      *) warn "Invalid selection." ;;
    esac
    printf '\n'; read -r -p 'Press Enter to return to menu...' _
  done
}

dry_run(){
  step "Dry Run / Preview"
  printf 'No installation, update, uninstall, or file deletion will be performed.\n\n'
  printf 'Would inspect:\n'
  printf '  • Linux distro and package manager\n  • CPU architecture, RAM and free disk\n  • Pterodactyl directory: %s\n' "$PTERODACTYL_DIRECTORY"
  printf '  • Node.js 22, npm, Yarn, PHP and Composer availability\n'
  printf '  • Blueprint files and .blueprintrc\n'
  printf '  • Network access to official Blueprint/Pterodactyl release endpoints\n'
  printf '  • Existing .env before destructive operations\n'
  printf '\n%sPreview complete. No changes were made.%s\n' "$GREEN" "$RESET"
}

backup_only(){ backup_before_uninstall; }

main(){
  banner
  preflight >/dev/null
  menu
}

if [[ "${1:-}" == "--install" ]]; then install_blueprint
elif [[ "${1:-}" == "--update" ]]; then update_blueprint
elif [[ "${1:-}" == "--reinstall" ]]; then reinstall_blueprint
elif [[ "${1:-}" == "--repair" ]]; then repair_installation
elif [[ "${1:-}" == "--doctor" ]]; then check_system
elif [[ "${1:-}" == "--config" ]]; then show_configuration
elif [[ "${1:-}" == "--uninstall" ]]; then uninstall_blueprint
elif [[ "${1:-}" == "--update-panel" ]]; then update_pterodactyl
elif [[ "${1:-}" == "--backup" ]]; then backup_only
elif [[ "${1:-}" == "--dry-run" ]]; then dry_run
elif [[ "${1:-}" == "--version" ]]; then printf '%s\n' "$VERSION"
elif [[ "${1:-}" == "--help" || "${1:-}" == "-h" ]]; then
  cat <<EOF
ROOTSUNNYLAB Blueprint Manager $VERSION

Usage: $0 [option]
  --install       Install Blueprint
  --update        Update Blueprint (stable/dev/fork menu)
  --reinstall     Reinstall Blueprint
  --repair        Diagnose and repair Blueprint
  --doctor        Run system diagnostics
  --config        Show configuration
  --uninstall     Safely remove Blueprint-specific files
  --update-panel  Update Pterodactyl panel
  --backup        Backup .env and Blueprint configuration
  --dry-run       Preview checks without changing anything
  --version       Show version
  --help          Show this help
EOF
else menu
fi

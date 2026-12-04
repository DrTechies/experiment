#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
CACHE="${XDG_CACHE_HOME:-$HOME/.cache}/gta6prototype-builder"
WORK="$CACHE/work"
GODOT_DIR="$CACHE/godot"
TEMPLATE_ROOT="${XDG_DATA_HOME:-$HOME/.local/share}/godot/export_templates"
APPIMAGE_TOOL="$CACHE/appimagetool"
OUTPUT="$ROOT/GTA6Prototype-Linux.AppImage"
PROJECT="GTA6Prototype"

say() { printf '\n\033[1;36m[GTA6 Builder]\033[0m %s\n' "$*"; }
die() { printf '\n[GTA6 Builder] ERROR: %s\n' "$*" >&2; exit 1; }
need() { command -v "$1" >/dev/null 2>&1 || die "Missing required utility: $1"; }

need curl
need unzip
need python3
need sha256sum

mkdir -p "$CACHE" "$WORK" "$GODOT_DIR" "$ROOT/Build"

# Use a cached official Godot 4 release. No system-wide installation is made.
if [[ -z "${GODOT_VERSION:-}" ]]; then
  say "Checking the latest stable Godot 4 release..."
  GODOT_TAG="$(python3 -c 'import json,urllib.request; d=json.load(urllib.request.urlopen("https://api.github.com/repos/godotengine/godot/releases/latest",timeout=30)); print(d["tag_name"])')"
else
  GODOT_TAG="$GODOT_VERSION"
  [[ "$GODOT_TAG" == *-stable ]] || GODOT_TAG="${GODOT_TAG}-stable"
fi

[[ "$GODOT_TAG" =~ ^4\.[0-9]+\.[0-9]+-stable$ ]] || die "Expected a stable Godot 4 release, got: $GODOT_TAG"
GODOT_VERSION_NUMBER="${GODOT_TAG%-stable}"
GODOT_ZIP="$CACHE/Godot_v${GODOT_TAG}_linux.x86_64.zip"
TEMPLATE_ZIP="$CACHE/Godot_v${GODOT_TAG}_export_templates.tpz"
GODOT_BIN="$GODOT_DIR/Godot_v${GODOT_TAG}_linux.x86_64"
TEMPLATE_DIR="$TEMPLATE_ROOT/${GODOT_VERSION_NUMBER}.stable"

if [[ ! -x "$GODOT_BIN" ]]; then
  say "Downloading Godot $GODOT_TAG (cached for future builds)..."
  curl -fL --retry 3 --retry-delay 2 \
    "https://github.com/godotengine/godot/releases/download/$GODOT_TAG/Godot_v${GODOT_TAG}_linux.x86_64.zip" \
    -o "$GODOT_ZIP"
  unzip -oq "$GODOT_ZIP" -d "$GODOT_DIR"
  chmod +x "$GODOT_BIN"
fi

if [[ ! -f "$TEMPLATE_DIR/linux_release.x86_64" ]]; then
  say "Downloading matching Godot export templates..."
  curl -fL --retry 3 --retry-delay 2 \
    "https://github.com/godotengine/godot/releases/download/$GODOT_TAG/Godot_v${GODOT_TAG}_export_templates.tpz" \
    -o "$TEMPLATE_ZIP"
  mkdir -p "$WORK/templates" "$TEMPLATE_DIR"
  rm -rf "$WORK/templates"/*
  unzip -oq "$TEMPLATE_ZIP" -d "$WORK/templates"
  [[ -d "$WORK/templates/templates" ]] || die "Unexpected export-template archive layout."
  cp -a "$WORK/templates/templates/." "$TEMPLATE_DIR/"
fi

if [[ ! -x "$APPIMAGE_TOOL" ]]; then
  say "Downloading AppImage packaging tool..."
  curl -fL --retry 3 --retry-delay 2 \
    "https://github.com/AppImage/AppImageKit/releases/download/continuous/appimagetool-x86_64.AppImage" \
    -o "$APPIMAGE_TOOL"
  chmod +x "$APPIMAGE_TOOL"
fi

say "Importing Godot project resources..."
"$GODOT_BIN" --headless --editor --path "$ROOT" --quit

say "Exporting optimized Linux game..."
mkdir -p "$ROOT/Build/Linux"
"$GODOT_BIN" --headless --path "$ROOT" --export-release "Linux/X11" "$ROOT/Build/Linux/$PROJECT.x86_64"

GAME="$ROOT/Build/Linux/$PROJECT.x86_64"
PCK="$ROOT/Build/Linux/$PROJECT.pck"
[[ -s "$GAME" ]] || die "Godot did not produce the Linux executable."
[[ -s "$PCK" ]] || die "Godot did not produce the game PCK."

APPDIR="$ROOT/Build/AppDir"
rm -rf "$APPDIR"
mkdir -p "$APPDIR/usr/bin" "$APPDIR/usr/share/applications" "$APPDIR/usr/share/icons/hicolor/256x256/apps"
install -m 755 "$GAME" "$APPDIR/usr/bin/$PROJECT.x86_64"
install -m 644 "$PCK" "$APPDIR/usr/bin/$PROJECT.pck"

cat > "$APPDIR/AppRun" <<'APPRUN'
#!/usr/bin/env bash
set -e
HERE="$(cd -- "$(dirname -- "$(readlink -f -- "$0")")" && pwd)"
cd "$HERE/usr/bin"
exec "./GTA6Prototype.x86_64" "$@"
APPRUN
chmod 755 "$APPDIR/AppRun"

cat > "$APPDIR/gta6prototype.desktop" <<'DESKTOP'
[Desktop Entry]
Name=GTA6Prototype
Comment=Explore a procedural coastal city
Exec=AppRun
Icon=gta6prototype
Type=Application
Categories=Game;Simulation;
Terminal=false
DESKTOP
cp "$APPDIR/gta6prototype.desktop" "$APPDIR/usr/share/applications/gta6prototype.desktop"

cat > "$APPDIR/gta6prototype.svg" <<'SVG'
<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256">
<defs><linearGradient id="sky" x2="0" y2="1"><stop stop-color="#1b5874"/><stop offset="1" stop-color="#f1a36b"/></linearGradient><linearGradient id="sea" x2="0" y2="1"><stop stop-color="#20a7ae"/><stop offset="1" stop-color="#06354c"/></linearGradient></defs>
<rect width="256" height="256" rx="48" fill="url(#sky)"/><circle cx="186" cy="68" r="27" fill="#ffd49b"/>
<path d="M0 151L45 111 82 142 122 93 164 141 205 106 256 145V256H0Z" fill="#173c4d"/>
<path d="M0 178Q62 153 126 180T256 174V256H0Z" fill="url(#sea)"/>
<path d="M20 201H236M43 219H213" stroke="#bce8df" stroke-width="4" stroke-linecap="round" opacity=".8"/>
<path d="M31 152V111H57V152M69 152V91H96V152M105 152V119H128V152M143 152V83H174V152M186 152V109H218V152" fill="#25495a" stroke="#83b8b7" stroke-width="3"/>
</svg>
SVG
cp "$APPDIR/gta6prototype.svg" "$APPDIR/usr/share/icons/hicolor/256x256/apps/gta6prototype.svg"

say "Creating one-file AppImage..."
rm -f "$OUTPUT"
export APPIMAGE_EXTRACT_AND_RUN=1
ARCH=x86_64 "$APPIMAGE_TOOL" "$APPDIR" "$OUTPUT"
chmod +x "$OUTPUT"
sha256sum "$OUTPUT"
say "Done: $OUTPUT"

#!/usr/bin/env bash
set -euo pipefail
STAGED_DIR="${1:?Usage: make-appimage.sh <staged-build-directory> <output.AppImage>}"
OUTPUT="${2:?Output AppImage path required}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APPDIR="$ROOT/Build/AppDir"
TOOL="${APPIMAGETOOL:-appimagetool}"
[[ -d "$STAGED_DIR" ]] || { echo "Staged packaged build missing: $STAGED_DIR" >&2; exit 2; }
command -v "$TOOL" >/dev/null || { echo "Install appimagetool or set APPIMAGETOOL." >&2; exit 3; }
rm -rf "$APPDIR"
mkdir -p "$APPDIR/usr/bin" "$APPDIR/usr/share/applications" "$APPDIR/usr/share/icons/hicolor/256x256/apps"
cp -a "$STAGED_DIR/." "$APPDIR/usr/bin/"
cat > "$APPDIR/AppRun" <<'RUN'
#!/usr/bin/env bash
set -e
HERE="$(dirname "$(readlink -f "$0")")"
GAME="$(find "$HERE/usr/bin" -type f -path '*/Binaries/Linux/GTA6Prototype' -perm -111 -print -quit)"
if [[ -z "$GAME" ]]; then echo "Game executable missing from AppImage payload." >&2; exit 1; fi
cd "$(dirname "$GAME")"
exec "$GAME" "$@"
RUN
chmod +x "$APPDIR/AppRun"
cat > "$APPDIR/gta6prototype.desktop" <<'DESKTOP'
[Desktop Entry]
Name=GTA6Prototype
Exec=AppRun
Icon=gta6prototype
Type=Application
Categories=Game;
DESKTOP
cat > "$APPDIR/gta6prototype.svg" <<'SVG'
<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256"><defs><linearGradient id="g" x2="0" y2="1"><stop stop-color="#20cce4"/><stop offset="1" stop-color="#0b2034"/></linearGradient></defs><rect width="256" height="256" rx="52" fill="url(#g)"/><path d="M20 180h42v-48h40v-64h32v88h32v-52h28v76H20z" fill="#12283a"/><path d="M32 196h192" stroke="#ffd27a" stroke-width="8" stroke-linecap="round"/></svg>
SVG
cp "$APPDIR/gta6prototype.svg" "$APPDIR/usr/share/icons/hicolor/256x256/apps/gta6prototype.svg"
cat > "$APPDIR/usr/share/applications/gta6prototype.desktop" <<'DESKTOP'
[Desktop Entry]
Name=GTA6Prototype
Exec=AppRun
Icon=gta6prototype
Type=Application
Categories=Game;
DESKTOP
ARCH="${ARCH:-x86_64}" "$TOOL" "$APPDIR" "$OUTPUT"
echo "AppImage ready: $OUTPUT"

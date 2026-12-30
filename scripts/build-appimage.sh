#!/usr/bin/env bash
# Buduje przenośny plik .AppImage z dystrybucji app-image wygenerowanej przez Compose Desktop.
# Wymagania: Linux x86_64, curl, uprawnienia do zapisu w katalogu wyjściowym.
# Użycie: scripts/build-appimage.sh [ścieżka_wyjściowa.AppImage]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_NAME="Trinity Utility"
VERSION="1.0.0"
APP_IMAGE_DIR="$ROOT/app/build/compose/binaries/main/app/$APP_NAME"
OUT_FILE="${1:-$ROOT/app/build/compose/binaries/main/appimage/TrinityUtility-${VERSION}-x86_64.AppImage}"
TOOL="${APPIMAGETOOL:-$ROOT/build/tools/appimagetool-x86_64.AppImage}"
TOOL_URL="https://github.com/AppImage/appimagetool/releases/download/continuous/appimagetool-x86_64.AppImage"
ICON="$ROOT/app/icons/trinity-utility.png"

if [ ! -d "$APP_IMAGE_DIR" ]; then
    echo "Brak katalogu $APP_IMAGE_DIR – najpierw uruchom: ./gradlew :app:createDistributable" >&2
    exit 1
fi

if [ ! -x "$TOOL" ]; then
    mkdir -p "$(dirname "$TOOL")"
    echo "Pobieram appimagetool do $TOOL ..."
    curl -fsSL -o "$TOOL" "$TOOL_URL"
    chmod +x "$TOOL"
fi

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
APPDIR="$WORK/AppDir"
mkdir -p "$APPDIR"
cp -a "$APP_IMAGE_DIR/." "$APPDIR/"

ln -sf "bin/$APP_NAME" "$APPDIR/AppRun"
cp "$ICON" "$APPDIR/trinity-utility.png"
cp "$ICON" "$APPDIR/.DirIcon"

cat > "$APPDIR/trinity-utility.desktop" <<'EOF'
[Desktop Entry]
Type=Application
Name=Trinity Utility
Comment=Narzędzia parafialne (Plan miesiąca, Ogłoszenia, Statystyka)
Exec=AppRun %F
Icon=trinity-utility
Terminal=false
Categories=Office;
StartupWMClass=com-trinityutility-app-MainKt
EOF

mkdir -p "$(dirname "$OUT_FILE")"
rm -f "$OUT_FILE"
ARCH=x86_64 "$TOOL" --no-appstream "$APPDIR" "$OUT_FILE"
echo "Zbudowano: $OUT_FILE"

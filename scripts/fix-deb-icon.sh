#!/usr/bin/env bash
# Zastępuje ikonę wpisu .desktop w pakiecie .deb prawidłową ikoną aplikacji.
#
# jpackage (JDK 25) przy pakowaniu .deb z gotowego app-image gubi ikonę przekazaną
# przez --icon i wstawia domyślną ikonę Java („Duke”) w `lib/<nazwa>.png`, na którą
# wskazuje wpis .desktop. Skrypt podmienia ten plik na wysokiej jakości ikonę
# aplikacji, dzięki czemu menu/pulpit pokazują właściwą ikonę już po instalacji.
#
# Użycie: scripts/fix-deb-icon.sh <plik.deb> <ikona.png>
set -euo pipefail

DEB="${1:?Podaj ścieżkę pliku .deb}"
ICON="${2:?Podaj ścieżkę pliku ikony .png}"

if [ ! -f "$DEB" ]; then
    echo "Brak pliku pakietu: $DEB" >&2
    exit 1
fi
if [ ! -f "$ICON" ]; then
    echo "Brak pliku ikony: $ICON" >&2
    exit 1
fi

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
ROOT="$WORK/root"
mkdir -p "$ROOT"
dpkg-deb -R "$DEB" "$ROOT"

DESKTOP_FILE="$(find "$ROOT" -path '*/opt/*/lib/*.desktop' -print -quit)"
if [ -z "$DESKTOP_FILE" ]; then
    echo "Nie znaleziono wpisu .desktop w pakiecie $DEB" >&2
    exit 1
fi

ICON_TARGET="$(sed -n 's/^Icon=//p' "$DESKTOP_FILE" | head -n 1)"
if [ -z "$ICON_TARGET" ]; then
    echo "Wpis .desktop nie zawiera pola Icon=" >&2
    exit 1
fi

ICON_REL="${ICON_TARGET#/}"
ICON_DEST="$ROOT/$ICON_REL"
mkdir -p "$(dirname "$ICON_DEST")"
install -m 0644 "$ICON" "$ICON_DEST"

rm -f "$DEB"
dpkg-deb --root-owner-group -b "$ROOT" "$DEB" >/dev/null
echo "Naprawiono ikonę w pakiecie: $DEB -> $ICON_TARGET"

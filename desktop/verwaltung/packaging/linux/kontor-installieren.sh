#!/bin/sh
# Kontor Verwaltung für Linux – Installation für den aktuellen Benutzer (keine Administratorrechte nötig).
#   ./kontor-installieren.sh              installieren oder auf diese Version aktualisieren
#   ./kontor-installieren.sh --entfernen  Programm und Startmenü-Eintrag entfernen
# Ihre Daten (geöffnete Stände, Einstellungen, Protokoll) in ~/.local/share/Kontor bleiben immer erhalten.
set -e
SRC="$(cd "$(dirname "$0")" && pwd)"
DATA="${XDG_DATA_HOME:-$HOME/.local/share}"
TARGET="$DATA/kontor-verwaltung"
APPS="$DATA/applications"
ICON="$DATA/icons/hicolor/256x256/apps/kontor-verwaltung.png"
ENTRY="$APPS/kontor-verwaltung.desktop"

refresh_menu() {
    command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APPS" >/dev/null 2>&1 || true
    command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q -t "$DATA/icons/hicolor" >/dev/null 2>&1 || true
    for k in kbuildsycoca6 kbuildsycoca5; do
        if command -v $k >/dev/null 2>&1; then $k >/dev/null 2>&1 || true; break; fi
    done
    return 0
}

if [ "$1" = "--entfernen" ]; then
    rm -rf "$TARGET"
    rm -f "$ENTRY" "$ICON"
    refresh_menu
    echo "Kontor Verwaltung wurde entfernt. Ihre Daten in $DATA/Kontor sind erhalten geblieben."
    exit 0
fi

if [ ! -x "$SRC/bin/Kontor-Verwaltung" ]; then
    echo "Das Programm wurde nicht gefunden. Bitte starten Sie dieses Skript aus dem entpackten Ordner Kontor-Verwaltung." >&2
    exit 1
fi
if [ "$SRC" = "$TARGET" ]; then
    echo "Kontor Verwaltung ist bereits hier installiert. Zum Aktualisieren starten Sie das Skript aus dem neu entpackten Ordner." >&2
    exit 1
fi
if pgrep -f "$TARGET/bin/Kontor-Verwaltung" >/dev/null 2>&1; then
    echo "Kontor Verwaltung läuft gerade. Bitte schließen Sie das Programm und starten Sie die Installation dann erneut." >&2
    exit 1
fi
if [ -d /opt/kontor-verwaltung ]; then
    echo "Hinweis: Kontor Verwaltung ist zusätzlich als Systempaket installiert (/opt/kontor-verwaltung)."
    echo "Dann erscheinen zwei Einträge im Startmenü. Das Systempaket entfernen Sie über Pamac bzw. Ihre Softwareverwaltung."
fi

# Install or update: replace the program folder as a whole (data lives elsewhere).
mkdir -p "$DATA"
rm -rf "$TARGET.neu"
cp -a "$SRC" "$TARGET.neu"
rm -rf "$TARGET"
mv "$TARGET.neu" "$TARGET"

mkdir -p "$APPS" "$(dirname "$ICON")"
cp "$TARGET/lib/Kontor-Verwaltung.png" "$ICON"
cat > "$ENTRY" <<DESKTOP
[Desktop Entry]
Type=Application
Name=Kontor Verwaltung
GenericName=Stammdaten und Prüfung
Comment=Kunden, Artikel und Einstellungen vom Tablet am Computer prüfen und pflegen
Exec="$TARGET/bin/Kontor-Verwaltung"
Icon=kontor-verwaltung
Terminal=false
Categories=Office;Finance;
StartupWMClass=de-chc-kontor-verwaltung-MainKt
DESKTOP
chmod +x "$ENTRY"
refresh_menu
echo "Kontor Verwaltung ist installiert und steht im Startmenü unter „Büro“."
echo "Den entpackten Ordner können Sie jetzt löschen."

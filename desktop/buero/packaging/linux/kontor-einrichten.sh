#!/bin/sh
# Kontor Büro – Startmenü-Eintrag für den aktuellen Benutzer anlegen oder entfernen (keine Administratorrechte nötig).
#   ./kontor-einrichten.sh            Eintrag anlegen (oder nach dem Verschieben des Ordners erneuern)
#   ./kontor-einrichten.sh --entfernen   Eintrag entfernen (Ihre Daten in ~/.local/share/Kontor bleiben erhalten)
set -e
DIR="$(cd "$(dirname "$0")" && pwd)"
APPS="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
ENTRY="$APPS/kontor-buero.desktop"

if [ "$1" = "--entfernen" ]; then
    rm -f "$ENTRY"
    command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APPS" >/dev/null 2>&1 || true
    echo "Der Startmenü-Eintrag „Kontor Büro“ wurde entfernt."
    exit 0
fi

if [ ! -x "$DIR/bin/Kontor-Buero" ]; then
    echo "Das Programm wurde nicht gefunden. Bitte starten Sie dieses Skript aus dem entpackten Ordner Kontor-Buero." >&2
    exit 1
fi

mkdir -p "$APPS"
cat > "$ENTRY" <<DESKTOP
[Desktop Entry]
Type=Application
Name=Kontor Büro
GenericName=Rechnungen und Kunden
Comment=Rechnungen, Kunden und Belege vom Tablet am Computer ansehen, drucken und versenden
Exec="$DIR/bin/Kontor-Buero"
Icon=$DIR/lib/Kontor-Buero.png
Terminal=false
Categories=Office;Finance;
StartupWMClass=de-chc-kontor-desktop-MainKt
DESKTOP
chmod +x "$ENTRY"
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APPS" >/dev/null 2>&1 || true
echo "„Kontor Büro“ steht jetzt im Startmenü (unter Büro)."
echo "Wenn Sie den Ordner verschieben, führen Sie dieses Skript dort einfach noch einmal aus."

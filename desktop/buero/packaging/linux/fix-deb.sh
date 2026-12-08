#!/bin/sh
# Post-processes the .deb from jpackage (D-W10): menu name „Kontor Büro“ (jpackage uses „Kontor-Buero“) and the
# window class, so KDE/GNOME show the Kontor icon in the taskbar too. Usage: fix-deb.sh <in.deb> <out.deb>
set -e
IN="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; OUT="$2"
WORK="$(mktemp -d)"
fakeroot sh -c "
  dpkg-deb -R '$IN' '$WORK/d'
  f=\$(ls '$WORK'/d/opt/kontor-buero/lib/*.desktop)
  sed -i 's/^Name=.*/Name=Kontor Büro/' \"\$f\"
  grep -q '^StartupWMClass=' \"\$f\" || echo 'StartupWMClass=de-chc-kontor-desktop-MainKt' >> \"\$f\"
  dpkg-deb -Zxz -b '$WORK/d' '$OUT' >/dev/null
"
rm -rf "$WORK"

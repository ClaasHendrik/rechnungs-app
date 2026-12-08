#!/bin/sh
# Post-processes the .deb from jpackage (D-W10). The menu entry „Kontor Verwaltung“ (packaging/linux/kontor-verwaltung.desktop,
# with StartupWMClass for the taskbar icon) and the icon become ordinary package files under /usr/share, like in the
# Arch package. jpackage's postinst/prerm called xdg-desktop-menu, which aborts the whole install on systems without
# a writable menu directory; they are replaced by scripts that only refresh caches and never fail.
# Usage: fix-deb.sh <in.deb> <out.deb>
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
IN="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; OUT="$2"
WORK="$(mktemp -d)"
cat > "$WORK/refresh" <<'SCRIPT'
#!/bin/sh
# Refresh menu and icon caches; never fails (D-W10).
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database -q /usr/share/applications || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q -t /usr/share/icons/hicolor || true
exit 0
SCRIPT
fakeroot sh -c "
  set -e
  dpkg-deb -R '$IN' '$WORK/d'
  rm -f '$WORK'/d/opt/kontor-verwaltung/lib/*.desktop
  install -Dm644 '$HERE/kontor-verwaltung.desktop' '$WORK/d/usr/share/applications/kontor-verwaltung.desktop'
  install -Dm644 '$WORK/d/opt/kontor-verwaltung/lib/Kontor-Verwaltung.png' '$WORK/d/usr/share/icons/hicolor/256x256/apps/kontor-verwaltung.png'
  install -m755 '$WORK/refresh' '$WORK/d/DEBIAN/postinst'
  install -m755 '$WORK/refresh' '$WORK/d/DEBIAN/postrm'
  rm -f '$WORK/d/DEBIAN/prerm'
  dpkg-deb -Zxz -b '$WORK/d' '$OUT' >/dev/null
"
rm -rf "$WORK"

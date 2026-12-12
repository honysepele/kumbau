#!/bin/sh
set -eu
for tool in cpio gzip find; do
  command -v "$tool" >/dev/null 2>&1 || { echo "Perlu $tool (Termux: pkg install cpio)"; exit 1; }
done
BUSYBOX="${1:?Gunakan: sh build-guest-initrd.sh ./busybox [initrd.img]}"
OUT="${2:-initrd.img}"
[ -f "$BUSYBOX" ] || { echo "BusyBox tidak ditemukan: $BUSYBOX"; exit 1; }
ROOT="$(mktemp -d)"
trap 'rm -rf "$ROOT"' EXIT
mkdir -p "$ROOT/bin" "$ROOT/proc" "$ROOT/sys" "$ROOT/dev" "$ROOT/tmp" "$ROOT/root"
cp "$BUSYBOX" "$ROOT/bin/busybox"
chmod 755 "$ROOT/bin/busybox"
for applet in sh ash mount umount ls cat echo id whoami pwd uname mkdir rm cp mv ps stty setsid cttyhack poweroff reboot sleep dmesg getprop; do
  ln -sf busybox "$ROOT/bin/$applet"
done
cat > "$ROOT/init" <<'INIT'
#!/bin/busybox sh
/bin/busybox mount -t proc proc /proc
/bin/busybox mount -t sysfs sysfs /sys
/bin/busybox mount -t devtmpfs devtmpfs /dev
export PATH=/bin HOME=/root
exec /bin/busybox setsid /bin/busybox cttyhack /bin/sh
INIT
chmod 755 "$ROOT/init"
(cd "$ROOT" && find . | cpio -o -H newc | gzip -9) > "$OUT"
echo "Selesai: $OUT ($(wc -c < "$OUT") byte)"

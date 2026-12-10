#!/usr/bin/env python3
"""Reduce the pinned Termux QEMU recipe to an Android-host TCG ARM64 system emulator."""
from pathlib import Path
import re
import sys

recipe = Path(sys.argv[1])
source = recipe.read_text()

source, dep_count = re.subn(
    r"^TERMUX_PKG_DEPENDS=.*$",
    'TERMUX_PKG_DEPENDS="dtc, glib, libpixman, libslirp, qemu-common, resolv-conf, zlib"',
    source,
    count=1,
    flags=re.M,
)
source, build_dep_count = re.subn(
    r"^TERMUX_PKG_BUILD_DEPENDS=.*$",
    'TERMUX_PKG_BUILD_DEPENDS=""',
    source,
    count=1,
    flags=re.M,
)
targets = '''\tlocal QEMU_TARGETS=""

\t# System emulation.
\tQEMU_TARGETS+="aarch64-softmmu,"
\tQEMU_TARGETS+="arm-softmmu,"
\tQEMU_TARGETS+="i386-softmmu,"
\tQEMU_TARGETS+="m68k-softmmu,"
\tQEMU_TARGETS+="ppc64-softmmu,"
\tQEMU_TARGETS+="ppc-softmmu,"
\tQEMU_TARGETS+="riscv32-softmmu,"
\tQEMU_TARGETS+="riscv64-softmmu,"
\tQEMU_TARGETS+="x86_64-softmmu,"

\t# User mode emulation.
\tQEMU_TARGETS+="aarch64-linux-user,"
\tQEMU_TARGETS+="arm-linux-user,"
\tQEMU_TARGETS+="i386-linux-user,"
\tQEMU_TARGETS+="m68k-linux-user,"
\tQEMU_TARGETS+="ppc64-linux-user,"
\tQEMU_TARGETS+="ppc-linux-user,"
\tQEMU_TARGETS+="riscv32-linux-user,"
\tQEMU_TARGETS+="riscv64-linux-user,"
\tQEMU_TARGETS+="x86_64-linux-user"'''
if targets not in source:
    raise SystemExit("Could not locate pinned QEMU target list; refusing unsafe partial patch")
source = source.replace(targets, '\tlocal QEMU_TARGETS="aarch64-softmmu"', 1)

replacements = {
    "--audio-drv-list=pa": "--audio-drv-list=",
    "--enable-gnutls": "--disable-gnutls",
    "--enable-nettle": "--disable-nettle",
    "--enable-curses": "--disable-curses",
    "--enable-iconv": "--disable-iconv",
    "--enable-vnc": "--disable-vnc",
    "--enable-vnc-jpeg": "--disable-vnc-jpeg",
    "--enable-png": "--disable-png",
    "--enable-virtfs": "--disable-virtfs",
    "--enable-curl": "--disable-curl",
    "--enable-kvm": "--disable-kvm",
    "--enable-lzo": "--disable-lzo",
    "--enable-bzip2": "--disable-bzip2",
    "--enable-libssh": "--disable-libssh",
    "--enable-spice": "--disable-spice",
    "--enable-libusb": "--disable-libusb",
    "--enable-usb-redir": "--disable-usb-redir",
}
for old, new in replacements.items():
    source = source.replace(old, new)

if dep_count != 1 or build_dep_count != 1:
    raise SystemExit("Could not patch package dependency declarations")
if 'local QEMU_TARGETS="aarch64-softmmu"' not in source or "--disable-kvm" not in source:
    raise SystemExit("Minimal QEMU patch validation failed")

recipe.write_text(source)
print("Configured aarch64-softmmu only, TCG-only; KVM, GUI, audio, VNC, Spice and unrelated features disabled.")

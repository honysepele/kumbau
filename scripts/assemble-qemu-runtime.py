#!/usr/bin/env python3
"""Assemble and validate a relocatable Android/Bionic QEMU runtime bundle."""
from __future__ import annotations

import pathlib
import re
import shutil
import subprocess
import tempfile
import zipfile

root = pathlib.Path("qemu-output")
runtime = root / "runtime"
if runtime.exists():
    shutil.rmtree(runtime)
(runtime / "bin").mkdir(parents=True)
(runtime / "lib").mkdir(parents=True)
(runtime / "share").mkdir(parents=True)

binary = root / "extracted/data/data/com.termux/files/usr/bin/qemu-system-aarch64"
if not binary.is_file():
    candidates = list((root / "extracted").rglob("qemu-system-aarch64"))
    if not candidates:
        raise SystemExit("QEMU ARM64 executable missing from extracted package")
    binary = candidates[0]
shutil.copy2(binary, runtime / "bin/qemu-system-aarch64")

deb_files = list(pathlib.Path("termux-packages/output").rglob("*.deb"))
deb_files += list((root / "dependencies").glob("*.deb"))
with tempfile.TemporaryDirectory(prefix="kumbau-qemu-deps-") as temp:
    for index, deb in enumerate(dict.fromkeys(deb_files)):
        target = pathlib.Path(temp) / str(index)
        target.mkdir()
        subprocess.run(["dpkg-deb", "-x", str(deb), str(target)], check=True)
        libdir = target / "data/data/com.termux/files/usr/lib"
        if libdir.is_dir():
            shutil.copytree(libdir, runtime / "lib", dirs_exist_ok=True, symlinks=True)
        sharedir = target / "data/data/com.termux/files/usr/share/qemu"
        if sharedir.is_dir():
            shutil.copytree(sharedir, runtime / "share/qemu", dirs_exist_ok=True, symlinks=True)

exe = runtime / "bin/qemu-system-aarch64"
subprocess.run(["patchelf", "--set-rpath", "$ORIGIN/../lib", str(exe)], check=True)
dynamic = subprocess.check_output(["readelf", "-d", str(exe)], text=True)
if "/data/data/com.termux" in dynamic or "$ORIGIN/../lib" not in dynamic:
    raise SystemExit("QEMU RUNPATH is not relocatable")

platform = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so"}
bundled = {p.name for p in (runtime / "lib").rglob("*") if p.is_file() or p.is_symlink()}
needed_by_file: dict[str, list[str]] = {}
elfs = [exe] + [p for p in (runtime / "lib").rglob("*") if p.is_file() and not p.is_symlink()]
missing: set[str] = set()
for item in elfs:
    try:
        section = subprocess.check_output(["readelf", "-d", str(item)], text=True, stderr=subprocess.DEVNULL)
    except subprocess.CalledProcessError:
        continue
    needed = re.findall(r"Shared library: \[(.+?)\]", section)
    if needed:
        needed_by_file[str(item.relative_to(runtime))] = needed
        missing.update(name for name in needed if name not in bundled and name not in platform)

inspection = root / "inspection"
inspection.mkdir(exist_ok=True)
(inspection / "runtime-dynamic-section.txt").write_text(dynamic)
(inspection / "runtime-needed-libraries.txt").write_text(
    "\n".join(f"{path}: {', '.join(names)}" for path, names in sorted(needed_by_file.items()))
    + "\n\nMissing non-platform libraries:\n"
    + ("\n".join(sorted(missing)) if missing else "none")
    + "\n"
)
if missing:
    raise SystemExit("Missing runtime libraries: " + ", ".join(sorted(missing)))

(runtime / "README.txt").write_text(
    "KUMBAU QEMU ANDROID ARM64 RUNTIME (EXPERIMENTAL)\n"
    "Install this directory under the app-private filesDir/qemu directory.\n"
    "Executable: bin/qemu-system-aarch64\n"
    "Libraries: lib/ (bundled Bionic-compatible Termux dependencies)\n"
    "The executable RUNPATH is $ORIGIN/../lib, not a Termux absolute path.\n"
    "This bundle is not certified until --version is run on Android 11 ARM64.\n"
)
archive = root / "kumbau-qemu-private-runtime.zip"
with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
    for item in runtime.rglob("*"):
        if item.is_file():
            zf.write(item, item.relative_to(root))
subprocess.run(["sha256sum", str(archive)], check=True)
print(f"Runtime bundle created: {archive} ({archive.stat().st_size} bytes)")

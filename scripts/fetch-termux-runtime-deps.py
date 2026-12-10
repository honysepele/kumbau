#!/usr/bin/env python3
"""Fetch the runtime dependency closure for the Termux ARM64 QEMU .deb."""
from __future__ import annotations

import email
import gzip
import lzma
import pathlib
import re
import subprocess
import urllib.error
import urllib.request

REPOSITORIES = [
    "https://packages-cf.termux.dev/apt/termux-main",
    "https://packages.termux.dev/apt/termux-main",
    "https://mirror.nevacloud.com/applications/termux/termux-main",
]
INDEX_PATHS = (
    "/dists/stable/main/binary-aarch64/Packages.xz",
    "/dists/stable/main/binary-aarch64/Packages.gz",
    "/dists/stable/main/binary-aarch64/Packages",
)
OUTPUT = pathlib.Path("qemu-output/dependencies")
OUTPUT.mkdir(parents=True, exist_ok=True)


def fields_from_deb(path: pathlib.Path) -> dict[str, str]:
    raw = subprocess.check_output(["dpkg-deb", "-f", str(path)], text=True)
    result: dict[str, str] = {}
    key = None
    for line in raw.splitlines():
        if line[:1].isspace() and key:
            result[key] += " " + line.strip()
        elif ":" in line:
            key, value = line.split(":", 1)
            result[key] = value.strip()
    return result


def dependencies(value: str) -> list[str]:
    names = []
    for group in value.split(","):
        for alternative in group.split("|"):
            match = re.match(r"\s*([a-zA-Z0-9+_.-]+)", alternative)
            if match:
                names.append(match.group(1))
                break
    return names


def download_index() -> tuple[str, str]:
    errors = []
    for base in REPOSITORIES:
        for suffix in INDEX_PATHS:
            url = base + suffix
            try:
                print(f"Trying Termux package index: {url}", flush=True)
                request = urllib.request.Request(url, headers={"User-Agent": "Kumbau-QEMU-runtime-builder/1.0"})
                with urllib.request.urlopen(request, timeout=90) as response:
                    payload = response.read()
                if suffix.endswith(".xz"):
                    payload = lzma.decompress(payload)
                elif suffix.endswith(".gz"):
                    payload = gzip.decompress(payload)
                return base, payload.decode("utf-8", "replace")
            except (urllib.error.URLError, OSError, lzma.LZMAError, gzip.BadGzipFile) as exc:
                errors.append(f"{url}: {exc}")
    raise SystemExit("Unable to download Termux package index:\n" + "\n".join(errors))


BASE, stanzas = download_index()
records: dict[str, dict[str, str]] = {}
for stanza in stanzas.split("\n\n"):
    if not stanza.strip():
        continue
    message = email.message_from_string(stanza)
    name = message.get("Package")
    arch = message.get("Architecture")
    if name and arch in ("aarch64", "all") and name not in records:
        records[name] = dict(message.items())

existing = {}
for deb in OUTPUT.glob("*.deb"):
    meta = fields_from_deb(deb)
    if meta.get("Package"):
        existing[meta["Package"]] = deb

queue: list[str] = ["libdw"]  # QEMU links libdw.so.1, but the headless package metadata omits it.
for deb in pathlib.Path("qemu-output/package").glob("*.deb"):
    meta = fields_from_deb(deb)
    queue += dependencies(meta.get("Pre-Depends", "") + "," + meta.get("Depends", ""))

resolved: set[str] = set()
while queue:
    name = queue.pop(0)
    if name in resolved or name in existing:
        resolved.add(name)
        continue
    record = records.get(name)
    if not record:
        if name in {"libc", "libm", "libdl", "liblog", "libandroid"}:
            resolved.add(name)
            continue
        raise SystemExit(f"Unresolved Termux runtime dependency: {name}")
    filename = record.get("Filename")
    if not filename:
        raise SystemExit(f"No download path for dependency: {name}")
    destination = OUTPUT / pathlib.Path(filename).name
    if not destination.exists():
        errors = []
        downloaded = False
        for repository in REPOSITORIES:
            url = repository + "/" + filename
            try:
                print(f"Downloading {name}: {url}", flush=True)
                request = urllib.request.Request(
                    url,
                    headers={"User-Agent": "Mozilla/5.0 (compatible; Kumbau-QEMU-runtime-builder/1.0)"},
                )
                with urllib.request.urlopen(request, timeout=90) as response:
                    payload = response.read()
                if not payload.startswith(b"!<arch>"):
                    raise RuntimeError("download is not a Debian archive")
                destination.write_bytes(payload)
                downloaded = True
                break
            except (urllib.error.URLError, OSError, RuntimeError) as exc:
                errors.append(f"{url}: {exc}")
        if not downloaded:
            raise SystemExit(f"Unable to download dependency {name}:\\n" + "\\n".join(errors))
    resolved.add(name)
    queue += dependencies(record.get("Pre-Depends", "") + "," + record.get("Depends", ""))

print(f"Runtime dependency packages resolved: {len(resolved)}")
for name in sorted(resolved):
    print(name)

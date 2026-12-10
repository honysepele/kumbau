#!/usr/bin/env python3
"""Fetch the runtime dependency closure for the Termux ARM64 QEMU .deb."""
from __future__ import annotations

import email
import lzma
import pathlib
import re
import subprocess
import sys
import urllib.request

BASE = "https://packages.termux.dev/apt/termux-main"
INDEX = BASE + "/dists/stable/main/binary-aarch64/Packages.xz"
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
        # Alternatives are ordered; the first real package is selected.
        for alternative in group.split("|"):
            match = re.match(r"\s*([a-zA-Z0-9+_.-]+)", alternative)
            if match:
                names.append(match.group(1))
                break
    return names

print(f"Downloading Termux package index: {INDEX}", flush=True)
with urllib.request.urlopen(INDEX, timeout=90) as response:
    stanzas = lzma.decompress(response.read()).decode("utf-8", "replace")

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

queue: list[str] = []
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
        # Essential Android/Bionic system libraries are supplied by Android.
        if name in {"libc", "libm", "libdl", "liblog", "libandroid"}:
            resolved.add(name)
            continue
        raise SystemExit(f"Unresolved Termux runtime dependency: {name}")
    filename = record.get("Filename")
    if not filename:
        raise SystemExit(f"No download path for dependency: {name}")
    destination = OUTPUT / pathlib.Path(filename).name
    if not destination.exists():
        url = BASE + "/" + filename
        print(f"Downloading {name}: {url}", flush=True)
        urllib.request.urlretrieve(url, destination)
    resolved.add(name)
    queue += dependencies(record.get("Pre-Depends", "") + "," + record.get("Depends", ""))

print(f"Runtime dependency packages resolved: {len(resolved)}")
for name in sorted(resolved):
    print(name)

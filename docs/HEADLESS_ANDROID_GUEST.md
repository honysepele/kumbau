# Headless Android Guest — Kumbau UI ownership

## User-facing requirement

The user remains in the Kumbau application. Starting, stopping, installing apps, granting guest-root permission, and viewing guest status are controlled by Kumbau. The Android guest must never replace Kumbau with a full-screen Android launcher or guest desktop.

## Architecture decision

- QEMU runs as a child process inside Kumbau's private app sandbox, with TCG and no host-root dependency.
- The guest has its own kernel, system/vendor images, userdata image, PackageManager and guest-only root broker.
- Kumbau owns VM lifecycle, image verification, app import, per-package permission policy, logs and recovery.
- Guest UI is presented as an embedded surface inside Kumbau (for example, a guest framebuffer transported over a private local socket and rendered in a Kumbau view). The guest HOME/launcher is not shown as a separate Android activity on the host.
- QEMU's display output must not be discarded with `-display none` if the user expects to interact with graphical apps. A headless host process and an embedded guest display are different requirements: QEMU has no host window, while Kumbau renders the guest frame in its own UI.
- Input events from the Kumbau surface are forwarded only to the guest display/input device. Clipboard, files and network remain explicitly mediated.

## Security boundaries

- Never execute host `su`, mount host partitions, or expose host block devices to the guest.
- Guest root is separate from host root. Per-app grants are scoped to the guest package identity and can be revoked.
- Guest images are verified against pinned SHA-256 values before boot. Writable userdata remains in Kumbau private storage.
- Do not trust a guest-reported root indicator. Acceptance requires an in-guest `su -c id` result of `uid=0(root)`, plus a negative test for an unapproved package.
- The host Kumbau process must remain an ordinary Android application UID.

## Implementation gates

1. Q0: relocatable ARM64 QEMU + dependency bundle launches from Kumbau private storage on the target Android device.
2. Q1: a complete compatible ARM64 guest bundle (kernel, ramdisk, system, vendor and userdata) boots with TCG and reaches PackageManager readiness.
3. Q2: app install/launch/stop/restart and persistent guest storage work.
4. Q3: guest display and input are embedded in Kumbau; no host activity switch to a guest launcher.
5. Q4: guest-only root broker and per-app consent pass positive and negative tests.
6. Q5: lifecycle, low-memory, thermal, network and device compatibility tests pass.

## Current status (2026-12-12)

This document records the requested product behavior and architecture. It is not a claim that a bootable Android guest, embedded display, guest root, or app compatibility has been implemented. The current QEMU integration only installs a runtime ZIP and runs a version check. The experimental Termux-built binary still has a Termux-prefix/dependency issue; no complete Android guest bundle has been booted inside Kumbau. Do not expose a working VM or guest-root toggle until the corresponding gates pass.

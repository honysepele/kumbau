# Kumbau Virtual Engine — feasibility and implementation gate

## User requirement

Kumbau must host an Android guest environment. Root must be confined to that guest; the physical Android installation must remain unrooted. A root indicator is not sufficient: the acceptance test is a guest-side `su -c id` returning `uid=0(root)`, while a host-side check remains non-root. APK/APKS installation, app launch, persistence, networking, and GameGuardian compatibility are separate acceptance tests.

## Current Kumbau state

The current Apps screen only copies APK/APKS files into Kumbau's private `virtual-imports` directory. It does not install or execute them. No guest OS, root daemon, Magisk/SuperSU, or GameGuardian integration exists. Keep these capabilities visibly unavailable until they pass runtime tests.

## Candidate review: Wayondroid

Upstream: https://github.com/yoro1836/wayondroid

Wayondroid is the closest technical match to a complete Android guest in an ordinary app. It boots Waydroid/LineageOS 20 (Android 13) images using a userspace container runtime and userspace Binder implementation.

However, it is not currently an acceptable drop-in engine for Kumbau:

- Upstream describes the project as alpha and says it has been tested on a Galaxy S24 running Android 17; other phones are untested.
- The rootless backend runs as the host app UID and uses `tawcroot`; it does not start the root helper through host `su`.
- Its documented rootless command path executes a guest shell through `tawcroot`. This is not evidence that a guest `su` binary/daemon exists or that third-party apps such as GameGuardian can obtain root.
- The documented rootless path is 64-bit only and lists a guest memory requirement around 1.5–2 GB.
- The project is GPL-3.0. Incorporating or modifying its code requires a deliberate license-compatibility and distribution review.

The upstream root-enabled engine uses host `su` for namespace, mount, and loop-device operations. That mode violates Kumbau's no-host-root requirement and must not be used.

References:
- https://github.com/yoro1836/wayondroid
- https://github.com/yoro1836/wayondroid/blob/main/docs/rootless.md

## Decision

Do not vendor Wayondroid as if it already provides guest Magisk/SuperSU. Do not mark root as available based on a virtual UID, a spoofed root check, or a UI state. Do not use its root-enabled backend on an unrooted-host product.

A valid integration requires an engine-specific guest root bridge or a guest ROM containing a working `su` implementation, with permissions scoped to guest apps only. The bridge must be verified from inside a guest app/process, not merely from the host app's own shell.

## Required implementation sequence

1. Confirm host ABI and Android version at runtime; the target device class is Android 11, ARM64, but CI cannot prove device compatibility.
2. Establish that a candidate engine boots an Android guest on Android 11 ARM64 without host root.
3. Add persistent guest instance storage and verified ROM import/checksum handling.
4. Implement APK and split-APK/APKS installation inside the guest PackageManager.
5. Implement a guest-only root service and `su` client. Never grant root to the Kumbau host app or host Android.
6. Add a guest diagnostic screen that runs `id`, `which su`, `su -c id`, and reports exact stdout/exit status. A failed/missing test must show root unavailable.
7. Test app lifecycle, networking, storage isolation, and reboot persistence.
8. Test GameGuardian and a compatible test app in the same guest. Do not promise game compatibility before device tests.
9. Verify host remains non-root and no host root commands are invoked.
10. Build one APK only after the engine integration and automated checks are ready.

## Acceptance criteria

- Guest boot completes on a real Android 11 ARM64 device without root on the host.
- Guest `su -c id` returns exit code 0 and `uid=0(root)`.
- An ordinary guest app can request guest root through the guest's permission manager; an unapproved app cannot.
- Host `id` remains the normal application UID; host `su` is neither required nor invoked.
- APK and split APK/APKS packages install and launch inside the guest.
- Guest storage is separate from host app data and survives a guest restart.
- Network access works from guest apps.
- GameGuardian behavior is tested and documented separately.
- The UI reports each capability as unavailable until its corresponding test passes.

## Current status

Research/feasibility only. No guest engine has been integrated and no guest-root claim is made.
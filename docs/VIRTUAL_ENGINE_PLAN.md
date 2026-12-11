# Kumbau Virtual Engine — feasibility and implementation gate

## User requirement

Kumbau must provide an isolated app/guest space without rooting the physical Android host. Guest root is a separate future goal: a root indicator is not sufficient; acceptance requires a guest-side `su -c id` returning `uid=0(root)`, while the host remains an ordinary unrooted app. APK installation, app launch, persistence, networking, and GameGuardian compatibility are separate tests.

## Current implementation status

The current code integrates the BlackBox Android project as a Git submodule at `third_party/blackbox`. `CloneEngine.kt` calls BlackBox APIs to:
- list installed host apps that have launch intents;
- install a selected host app into BlackBox user 0;
- import a single APK into BlackBox user 0;
- list cloned packages and request their launch;
- request removal of a cloned package.

This is an **experimental integration**, not proof of device compatibility. CI compilation does not prove that installation, launch, storage isolation, persistence, or network access work on a physical device. Those behaviors must be tested and recorded by Android version, ABI, and device model. Split APK/APKS import is not currently promised.

No verified guest root service, guest `su`, Magisk/SuperSU, or GameGuardian integration is available. Do not display or document guest root as enabled until the guest-side acceptance tests pass. Kumbau must not invoke host `su` or require host root.

The repository also contains a separate QEMU runtime ZIP installer/version check. It only installs and checks a QEMU binary; it does not boot an Android guest and must not be described as a working Android virtual machine.

## Candidate review: Wayondroid

Upstream: https://github.com/yoro1836/wayondroid

Wayondroid is a candidate for a fuller Android guest, but it is not an accepted drop-in engine for Kumbau:

- Upstream describes the project as alpha and device support is limited.
- Its rootless backend runs as the host app UID and uses `tawcroot`; this does not prove that third-party guest apps can obtain guest root.
- The documented rootless path is 64-bit only and lists a guest memory requirement around 1.5–2 GB.
- The project is GPL-3.0. Incorporating or modifying its code requires a deliberate license-compatibility and distribution review.
- Its root-enabled backend uses host `su` for low-level operations and violates Kumbau's no-host-root requirement.

References:
- https://github.com/yoro1836/wayondroid
- https://github.com/yoro1836/wayondroid/blob/main/docs/rootless.md

## Safety and implementation decision

Do not treat a virtual UID, spoofed root check, or UI state as evidence of guest root. Do not use a backend that invokes host `su`. A valid guest-root design needs an engine-specific guest root bridge or guest image containing a working `su`, with permissions scoped to guest apps and verified from inside the guest process.

## Required validation sequence

1. Build from a clean checkout with submodules initialized.
2. Test BlackBox initialization on real Android devices; record Android version, ABI, and model.
3. Test cloning a host-installed app, importing a single APK, listing, launching, removing, and relaunching after app restart.
4. Test guest app data separation, lifecycle, storage persistence, and network access.
5. Test failure paths and ensure the UI reports actionable errors rather than false success.
6. Evaluate split APK/APKS support separately.
7. If a full Android guest is pursued, prove boot on the target Android/ABI without host root before implementing root.
8. Implement guest-only root and a diagnostic screen that runs `id`, `which su`, and `su -c id` inside the guest, recording exact output and exit status.
9. Verify the host remains non-root and no host root commands are invoked.
10. Test GameGuardian separately; do not promise compatibility before reproducible device tests.

## Acceptance criteria

- BlackBox initialization succeeds on documented real devices.
- A selected host app and a single APK can be installed and launched in the clone space.
- Clone app data is isolated from host app data and behavior across restart is documented.
- Network access works for cloned apps, or limitations are clearly documented.
- Failures are visible and do not produce false "installed" or "running" states.
- Guest root remains unavailable until guest-side `su -c id` returns `uid=0(root)` and permission isolation is verified.
- Host Android remains unrooted and host `su` is neither required nor invoked.
- GameGuardian compatibility is documented only after direct testing.

## Current status

BlackBox clone integration is present in source and builds have passed in earlier CI runs, but the latest clone-picker fix is still awaiting its own CI result at the time of this update. Real-device runtime testing remains outstanding. Guest root and GameGuardian support are not available or verified.

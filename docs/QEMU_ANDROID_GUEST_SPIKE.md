# Kumbau QEMU Android Guest — implementation spike

## Target

- Host: stock Android 11, ARM64, no host root and no `/dev/kvm` dependency.
- Emulator: QEMU `aarch64-softmmu` using TCG (`-accel tcg`).
- Guest: ARM64 Android userspace with a matching guest kernel, init/ramdisk, vendor components and writable userdata.
- Root: guest-only root service/manager. The host Kumbau process must remain an ordinary Android app UID.
- Apps: APK and split APK/APKS must be installed through the guest PackageManager and launched in the guest UI/session.

## Why this is not a one-file integration

QEMU can emulate ARM system CPUs in software, but it does not supply an Android operating system. A GSI is a system image, not a complete bootable virtual device by itself. The guest needs a compatible kernel and boot ramdisk, plus Android's vendor-side services and device configuration.

References:
- https://www.qemu.org/docs/master/about/emulation.html
- https://source.android.com/docs/core/tests/vts/gsi
- https://source.android.com/docs/core/architecture/partitions/generic-boot

The first performance target is intentionally conservative: prove boot and PackageManager readiness with one emulated vCPU before adding graphics acceleration, audio, multi-core tuning or game compatibility. TCG may be very slow on a phone.

## Q0 build investigation

The Android NDK supports cross-compiling native C/C++ projects for `aarch64-linux-android`; the compiler target must include the chosen Android API level. This alone does not make a QEMU build Android-compatible: QEMU's build also needs target-side libraries such as GLib and pixman, and correct cross-build metadata.

The Android Open Source Project maintains an Android-specific QEMU tree with scripts for building QEMU and its dependencies. Those scripts are a useful reference for dependency ordering and Android-specific patches, but they are part of the Android emulator build ecosystem and must not be assumed to produce a drop-in executable for a stock Android app. The standalone upstream-QEMU + NDK route and its runtime dependencies still need to be validated.

Research references:
- https://developer.android.com/ndk/guides/other_build_systems
- https://android.googlesource.com/platform/external/qemu-android/
- https://android.googlesource.com/platform/external/qemu/

**Q0 acceptance gate:** a reproducible ARM64 Android executable, its complete dependency/license manifest, and a successful `--version` run on a real Android 11 ARM64 phone. A Linux CI cross-link alone is not runtime proof.

## Integration boundary

Kumbau must own the VM lifecycle and persistent guest files inside its private app storage:

```text
Kumbau UI
  └─ VirtualEngineController (Kotlin)
       ├─ validate host ABI / RAM / free storage
       ├─ verify guest image manifest + SHA-256
       ├─ start/stop native qemu-system-aarch64
       ├─ manage private qcow2 userdata + snapshots
       └─ communicate over a private local control socket
            └─ Android ARM64 guest
                 ├─ Android init + PackageManager
                 ├─ guest app installer / launcher
                 └─ guest-only root broker + su
```

The QEMU executable must be built for Android ARM64 with the Android NDK and packaged as an app-native executable. It must never invoke host `su`, mount host partitions, or request root permissions. Guest disk images and imported packages remain under Kumbau's private storage.

## Milestones and gates

### Q0 — native emulator artifact
- Cross-compile a minimal `aarch64-softmmu` QEMU binary for Android ARM64.
- Include only required devices and TCG; omit unrelated target architectures.
- Verify the executable starts on Android 11 and reports its version.
- Record binary size, dependencies, licensing notices and SELinux/runtime constraints.

### Q1 — guest boot proof
- Select and pin a complete ARM64 Android guest bundle (kernel, ramdisk, system/vendor and userdata layout).
- Verify every downloaded artifact against a pinned SHA-256 manifest.
- Boot on an Android 11 ARM64 phone with TCG and no host root.
- Require Android boot completion and PackageManager readiness, not just a QEMU process.

### Q2 — app lifecycle
- Install APK and split APK/APKS into the guest using PackageInstaller/PackageManager.
- Launch, stop, relaunch and uninstall a test app in the guest.
- Verify guest storage persists after VM restart and remains isolated from host app data.

### Q3 — guest root
- Integrate a guest-only root broker and user-consent policy into the guest image.
- Verify from a guest app/process: `su -c id` exits 0 and prints `uid=0(root)`.
- Verify an unapproved guest app is denied.
- Verify the host process has no root and no host `su` invocation occurred.

### Q4 — network and compatibility
- Verify guest DNS and HTTP connectivity.
- Test rotation, process death, low-memory behavior and guest restart.
- Test GameGuardian only after Q0–Q3 pass; compatibility is a separate result and is not guaranteed by root alone.

## Current state (2026-12-11)

- QEMU has not yet been built or packaged into Kumbau.
- No complete Android guest bundle has been selected or booted.
- Guest installation, launch and root are still unavailable.
- APK workflow run `48637064093` (#75) was last observed running its Gradle `assembleDebug` step; no APK artifact had been uploaded at that observation.
- The QEMU build route is still under investigation; no CI-produced binary is to be represented as Android-device tested.
- Do not expose a Start VM or Root Enabled success state until the corresponding milestone's runtime checks pass.

## Acceptance rule

A milestone is complete only with reproducible logs from the target Android 11 ARM64 device. GitHub Actions compilation on an x86_64 runner is necessary but does not prove Android runtime compatibility, guest boot, guest root or app launch.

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

A plain Linux-host QEMU build is not the right artifact for this app. QEMU needs host-side libraries (at minimum GLib and Pixman for a normal build), and its Meson-based build must be configured for the actual host ABI.

A more concrete Android/Bionic route is available in the Termux package recipes. The current Termux QEMU recipe builds for the Android `aarch64-linux-android` platform and explicitly enables the `aarch64-softmmu` system target. It also carries Android-specific linker flags and a workaround for AArch64 setjmp. This is much closer to the target runtime than taking a Linux binary and renaming it.

However, the Termux binary is not automatically safe to bundle in Kumbau: Termux packages use Termux-specific prefix paths, shared-library locations and app data conventions. Kumbau must rebuild the required dependencies for its own package/runtime layout or bundle and resolve them privately, then test execution under Kumbau's Android 11 SELinux/app sandbox. Do not copy a Termux binary into the APK and mark Q0 complete without that work.

The AOSP Android Emulator QEMU tree is another reference, but its documented distribution targets desktop emulator hosts (Linux/macOS/Windows); it is not a ready-made Android-app-host executable.

Research references:
- https://github.com/termux/termux-packages/blob/master/x11-packages/qemu-system-x86-64/build.sh
- https://github.com/termux/termux-packages/blob/master/x11-packages/qemu-system-x86-64/qemu-system-aarch64.subpackage.sh
- https://github.com/termux/termux-packages/wiki/Building-packages
- https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-main-dev/android/docs/DEVELOPMENT.md
- https://www.qemu.org/docs/master/devel/build-environment.html

**Q0 acceptance gate:** a reproducible ARM64 Android executable, its complete dependency/license manifest, and a successful `--version` run from Kumbau's own private app storage on a real Android 11 ARM64 phone. A Linux CI cross-link alone is not runtime proof.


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

## Android guest hardware compatibility

The Termux artifact currently being built is upstream QEMU, not Google's Android Emulator QEMU fork. Standard Android Emulator ARM64 images expect the Android-specific `ranchu` machine and `goldfish` devices; upstream QEMU's generic `virt` board does not provide those devices. Therefore, do not pair a stock Google Emulator image with this binary and assume it will boot.

A more compatible candidate is an AOSP Cuttlefish ARM64 guest, whose virtual hardware is VirtIO-based. The community tools `cvd2img` and `start-avm` document converting Cuttlefish partitions into QEMU disk images and launching them on QEMU. Their normal launch scripts still assume Linux host daemons and/or KVM, so Kumbau needs a reduced Android-host launcher with TCG, user-mode networking, and only the guest services that can be supported in an ordinary app sandbox.

References:
- https://github.com/slp/cvd2img
- https://github.com/slp/start-avm
- https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-main-dev/android/docs/DEVELOPMENT.md

This path is a candidate, not a boot-proven Kumbau integration. First acceptance test: boot the selected ARM64 Cuttlefish-derived image under QEMU TCG and reach Android boot completion plus PackageManager readiness; then port the exact working disk layout and command line into Kumbau.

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

## Guest image selection constraints

A generic ARM64 GSI is available, including Android 11 ARM64, but it is only the Android system partition. It is not a bootable virtual device by itself: Kumbau still needs a compatible ARM64 guest kernel, init/ramdisk, vendor-side components and writable userdata. The official AOSP GSI documentation explicitly describes the GSI output as `system.img` and requires a matching device/vendor environment.

Cuttlefish publishes ARM64 phone guest bundles, and its standard documented launch path requires KVM on the host. Kumbau cannot simply embed the normal Cuttlefish launcher/host package: those host tools target Linux, while Kumbau runs inside Android. There is also a documented community path using Cuttlefish's `qemu_cli` VM manager, which makes a QEMU-backed guest worth testing; however, it does not prove that the host services run on Android or that TCG works with the exact image. The implementation candidate is to extract the matching ARM64 guest kernel/ramdisk/super/vendor images and reproduce the minimal QEMU invocation, forcing `-accel tcg` and avoiding KVM. This remains an experimental compatibility spike until a complete boot is demonstrated.

Candidate references:
- https://source.android.com/docs/core/tests/vts/gsi
- https://source.android.com/docs/devices/cuttlefish/get-started
- https://fedoraproject.org/wiki/Architectures/AArch64/Running_Android_in_QEMU_on_aarch64

Do not use a GSI ZIP alone as a guest bundle, and do not claim boot success until Android reports boot completion and PackageManager readiness.

## CI evidence (2026-12-11)

- QEMU ARM64 TCG build workflow run `48665194854` (run #10) completed successfully. The job built the Termux `qemu-system-aarch64-headless` package, inspected the ELF, and uploaded artifact `kumbau-qemu-android-arm64-experimental` (artifact ID `16465057680`).
- APK build workflow run `48665194988` (run #94) also completed successfully on the same commit `3af165d5f491b810a04afa738ec36ee9a732b68e`.
- The QEMU artifact was downloaded and inspected. It contains a 30,221,208-byte AArch64 executable and Debian packages; the executable is not yet suitable for direct APK bundling.
- **Confirmed integration blocker:** ELF `RUNPATH` is hard-coded to `/data/data/com.termux/files/usr/lib`. The binary also needs `libpixman-1.so`, GLib/GIO/GObject/GModule, `libslirp.so`, `libdw.so.1`, `libfdt.so`, zlib, zstd and other Android runtime libraries. The artifact does not yet provide a Kumbau-private, relocatable dependency closure. The package metadata also declares Termux packages such as `dtc`, `glib`, `libpixman`, `libslirp`, `qemu-common`, `resolv-conf`, and `zlib`.
- Therefore, successful CI compilation proves only that the executable was linked for Android ARM64; it does **not** prove it can launch inside Kumbau's private app sandbox. Do not copy this binary into the APK or expose a Start VM button yet.
- Next Q0 work: produce a relocatable Android app-private runtime bundle (including a reviewed dependency/license manifest), remove Termux-prefix assumptions, then run `qemu-system-aarch64 --version` on the target Android 11 ARM64 phone from Kumbau's private storage. Only after that proceed to Q1 guest image/boot work.

## Current state (verified 2026-12-11)

- QEMU ARM64 TCG cross-build: **CI success**.
- APK build: **CI success**.
- QEMU executable: **built and inspected, not yet runnable-proof in Kumbau**; its current Termux RUNPATH and dependency layout block direct integration.
- Complete Android guest bundle: not selected or booted.
- APK/APKS installation and launch inside guest: unavailable.
- Guest-only `su` / root manager: unavailable and untested.
- Host remains unrooted by design; no host `su` is to be used.
- GameGuardian compatibility: not tested and not promised.

## Acceptance rule

A milestone is complete only with reproducible logs from the target Android 11 ARM64 device. GitHub Actions compilation on an x86_64 runner is necessary but does not prove Android runtime compatibility, guest boot, guest root or app launch.

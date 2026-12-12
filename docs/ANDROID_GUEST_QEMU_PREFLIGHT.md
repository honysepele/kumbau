# Android guest preparation (QEMU TCG)

## Implemented in this change

- Detects whether the Android host exposes the `arm64-v8a` ABI.
- Selects a conservative single-vCPU QEMU TCG profile from physical RAM.
- For a host reporting up to 3.5 GiB RAM, the initial guest budget is **512 MiB**. This is a bring-up experiment, not a promise that a full Android desktop/framework will run acceptably.
- Checks that the installed `qemu-system-aarch64` binary executes.
- Checks for the three initial guest inputs under the app-private `files/android-guest/` directory: `kernel`, `ramdisk.img`, and `system.img`.
- Explicitly avoids KVM and host `su`.

## Important limitation

This is a preflight/profile implementation, **not an Android VM boot implementation**. Kumbau does not currently ship a verified Android guest kernel, ramdisk, system image, or complete board/device configuration. A generic QEMU `virt` machine is not automatically compatible with arbitrary Android system images. The preflight therefore reports `canAttemptBoot=false` until all inputs exist; it does not start QEMU with guessed boot arguments.

Software TCG is expected to be slow. Android guest boot must be proven on the actual target phone before adding a launch UI or describing Android guest/root as available.

## Guest-root acceptance gate

Guest root is still unavailable. It must be integrated into the guest image/runtime and verified from a cloned guest process with `su -c id` returning `uid=0(root)`. The host must remain unrooted, and no code path may invoke host `su`. A displayed virtual UID or the existing userspace command emulator does not satisfy this test.

## References

- QEMU ARM `virt` machine documentation: https://www.qemu.org/docs/master/system/arm/virt.html
- Android ARM64 under TCG bring-up example (x86_64 Linux host only): https://github.com/lhns/android-arm-tcg

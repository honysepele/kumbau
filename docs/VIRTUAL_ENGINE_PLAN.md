# Kumbau Virtual Engine — feasibility and implementation gate

## User requirement

Kumbau must provide an isolated app/guest space without rooting the physical Android host. Guest root is a separate goal: a root indicator is not sufficient; acceptance requires a guest-side `su -c id` returning `uid=0(root)`, while the host remains an ordinary unrooted app.

## Current implementation status

The BlackBox clone integration is experimental. CI compilation does not prove app installation, launch, persistence, storage isolation, or network access on a physical device.

The QEMU ZIP installer and version check only install/check a binary. The new Android guest preflight detects ARM64, selects a conservative RAM/CPU profile, checks QEMU execution, and checks for guest boot inputs. **It does not boot Android.** Kumbau does not yet contain a verified Android guest kernel, ramdisk, system image, or validated Android-on-QEMU device configuration.

For a host reporting up to 3.5 GiB RAM, the initial experimental profile is 512 MiB guest RAM, one vCPU, and single-threaded TCG. This is deliberately conservative and may still be too slow or unstable for a full Android guest on a 3 GB phone.

## Root and host isolation

No verified guest root service, guest `su`, Magisk/SuperSU, or GameGuardian integration is available. Do not display or document guest root as enabled until guest-side tests pass. Kumbau must not invoke host `su` or require host root.

The existing VirtualRootEngine is a userspace command emulator only. It is not a kernel, Android guest, or working `su` service for cloned apps.

## Required next steps

1. Obtain and review a legally redistributable ARM64 Android guest image specifically built for QEMU's supported virtual hardware.
2. Validate its kernel, ramdisk, partition layout, boot arguments, and graphics/input/network devices on the target Android phone.
3. Implement a cancellable QEMU process lifecycle, bounded logs, storage persistence, and low-memory safeguards.
4. Boot to Android framework readiness and test app installation/launch.
5. Integrate guest-only root into the guest image/runtime; verify guest `su -c id` returns `uid=0(root)`.
6. Verify host remains unrooted and no host `su` is called.
7. Test Magisk compatibility separately; an APK by itself does not install Magisk into a guest image.
8. Test GameGuardian separately; do not promise compatibility before device testing.

## Acceptance criteria

- Guest boots on the target phone without host root.
- Guest app data is isolated and persists as designed.
- Guest-side root works only within the guest and passes the `su -c id` test.
- Host Android remains unrooted.
- Low-memory devices fail safely rather than crashing the host.
- GameGuardian compatibility is claimed only after reproducible testing.

# Virtual Root runtime audit

## Audit result

The pinned BlackBox dependency is:

- Repository: `TeguFy/blackbox-android`
- Revision: `bf1623b7d45157bbc87be46a29352dd6bbbde9fa`

The current source does not provide a guest-process `su` interception callback.

## What was verified

- `Bcore/.../utils/ShellUtils.java` starts `su` or `sh` with
  `Runtime.getRuntime().exec(...)`. This is a helper owned by BlackBox, not
  a hook for arbitrary commands issued by apps running inside BlackBox.
- `NativeCore.java` exposes I/O redirection and property-spoofing JNI methods.
  The inspected Java API does not expose a process-launch or virtual-superuser
  callback.
- `BActivityThread` exposes the virtual app identity, but knowing the identity
  alone does not intercept process creation.
- An ordinary guest app can call `Runtime.exec`, `ProcessBuilder`, or native
  process APIs directly. Changing BlackBox's own `ShellUtils` would not cover
  those calls.

## Safe implementation boundary

A real implementation needs a maintained BlackBox fork and a process-scoped
guest-runtime interception point that:

1. Identifies the calling virtual package and user from trusted runtime state.
2. Recognizes only a documented virtual-root request.
3. Routes the request to Kumbau's allowlisted userspace emulator.
4. Returns bounded stdout, stderr, and exit status to the guest process.
5. Fails closed for unsupported commands and never falls back to host `su`.
6. Does not grant kernel privileges or attempt to bypass DRM, Play Integrity,
   anti-cheat, or other app security controls.

The interception must cover Java and native process-launch paths, or the feature
must explicitly document which paths are unsupported. It also needs tests on
supported Android API levels and physical devices.

## Current status

The Kumbau sandbox and internal bridge exist, but ordinary cloned applications
do not yet receive a working `su` implementation. This audit intentionally
does not add a misleading partial hook to BlackBox's internal ShellUtils.

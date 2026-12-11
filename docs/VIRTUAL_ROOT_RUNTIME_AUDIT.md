# Virtual Root runtime audit

## Audited dependency

- Kumbau repository: `honysepele/blackbox-android`
- Submodule path: `third_party/blackbox`
- Submodule commit: `5e3b288e050b0579e7ab6308baca56296e8231cb`
- Dependency branch at audit time: `kumbau-split-apk-support`

The submodule pointer in the Kumbau branch was checked directly. This replaces the older, incorrect audit reference to the upstream `TeguFy/blackbox-android` revision.

## Verified findings

- `Bcore/src/main/java/com/tegufy/blackbox/utils/ShellUtils.java` starts a process with `Runtime.getRuntime().exec(isRoot ? "su" : "sh")`. This is a BlackBox-owned helper; it is not an interception point for arbitrary guest application process launches.
- `NativeCore.java` exposes native initialization, I/O redirection, and property-spoofing methods. The inspected API has no process-launch or virtual-superuser callback.
- `BActivityThread` initializes the virtual application and knows its package/process identity, but that alone does not intercept process creation.
- `RuntimeHook.cpp` hooks `Runtime.nativeLoad` for native library loading. It does not hook `Runtime.exec`.
- The inspected `Android.mk` source list does not compile `RuntimeHook.cpp`; even compiling it would not add an `exec` hook because its implementation only targets `nativeLoad`.
- Guest code can launch processes through Java `Runtime.exec`, `ProcessBuilder`, and native APIs. Editing BlackBox's own `ShellUtils` would not cover those paths.

## Safe implementation boundary

A real implementation needs a reviewed guest-process interception mechanism and a trusted bridge to Kumbau. It must:

1. Identify the calling virtual package and user from trusted process state, not caller-supplied strings.
2. Recognize only a documented virtual-root request.
3. Route only allowlisted requests to Kumbau's userspace emulator.
4. Return bounded stdout/stderr and a correct exit status.
5. Fail closed for unsupported requests and never fall back to host `su`.
6. Explicitly document any Java or native process-launch paths it cannot cover.
7. Avoid bypassing DRM, Play Integrity, anti-cheat, or other application security controls.

The bridge currently lives in the Kumbau app module while BlackBox is a separate library module. A production integration therefore needs a deliberate IPC/module boundary; adding an app-module dependency to Bcore would create an invalid dependency direction.

## Current status

The userspace sandbox and internal bridge exist, but ordinary cloned applications do not yet receive a working `su` implementation. No hook or build success is claimed. Device tests across supported Android API levels are still required.

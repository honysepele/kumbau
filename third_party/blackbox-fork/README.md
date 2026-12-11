# Kumbau BlackBox Runtime Fork

This directory contains the maintained patch series for the pinned BlackBox dependency.
It is intentionally kept as patch source until a dedicated `honysepele/blackbox-android`
fork can be created and the upstream source can be vendored or referenced by a new submodule.

## Upstream base

- Repository: https://github.com/TeguFy/blackbox-android
- Pinned revision: `bf1623b7d45157bbc87be46a29352dd6bbbde9fa`
- License: retain the upstream license and notices when redistributing modified source.

## Patch status

- `0001-virtual-su-provider.patch`: adds an explicit provider seam to BlackBox's
  own `ShellUtils.execCommand(..., isRoot=true)` path and fails closed when no
  virtual provider is registered.
- This patch does **not** intercept arbitrary `Runtime.exec`, `ProcessBuilder`,
  native `execve`, or subprocess calls made directly by guest applications.
- Therefore it is a first safe seam, not complete process-wide virtual-root support.

## Required next runtime work

1. Add a process-scoped virtual command broker to the BlackBox guest process.
2. Hook Java process creation entry points used by the guest runtime and route
   only recognized virtual-root requests to the broker.
3. For native process creation, add ABI-specific interception in the BlackBox
   native library with strict package/process scoping.
4. Never delegate a guest `su` request to the host `su` binary.
5. Return virtual stdout, stderr, exit status, and lifecycle semantics.
6. Add instrumentation tests for Java `Runtime.exec`, `ProcessBuilder`, shell
   utility calls, and native process creation. Include a negative test proving
   that no host-root command is executed.

Do not claim compatibility with applications requiring kernel capabilities,
real mount namespaces, privileged Binder services, SELinux changes, or actual
system UID privileges. Do not use this mechanism to evade anti-cheat, DRM,
Play Integrity, or other app security controls.

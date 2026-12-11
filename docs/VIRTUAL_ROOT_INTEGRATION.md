# Virtual Root integration status

Kumbau's Virtual Root Engine is an experimental userspace emulator. It does not
change Linux credentials, grant Android system permissions, or invoke the host
device's `su` binary.

## Current implementation

- Creates a private sandbox directory under the Kumbau app data directory.
- Emulates a small allowlist of commands (`id`, `whoami`, `pwd`,
  `getprop`, and `mount`).
- Rejects shell chaining, redirection, and unknown commands.
- Exposes an internal `VirtualRootBridge.handleRequest()` boundary that
  validates the requested package against the installed BlackBox clone list.

## Important limitation

The bridge is not yet wired into BlackBox's process execution path. The pinned
BlackBox revision's `ShellUtils` starts `su` or `sh` using
`Runtime.getRuntime().exec()`; its `NativeCore` currently exposes I/O and
property hooks but no virtual-superuser request callback. Therefore ordinary
root apps will still not see a working `su` command.

## Required next integration work

1. Maintain a fork of BlackBox so Kumbau can change the virtual process runtime.
2. Add a process-scoped callback from the BlackBox runtime to
   `VirtualRootBridge`, carrying the virtual package identity.
3. Intercept only virtual `su` requests before host process execution; never
   fall back to host `su`.
4. Return the emulated command result through the virtual process's pipes and
   exit status.
5. Test with a harmless diagnostic app that requests `id` and `whoami`.

Until those steps are implemented and verified on a device, the feature must
remain labeled experimental and must not claim compatibility with ordinary
root applications.

# Process interception design (draft)

## Why the first patch is insufficient

The pinned BlackBox revision's native `RuntimeHook` only hooks `Runtime.nativeLoad`; it does not hook process creation. Its `ShellUtils` class calls `Runtime.getRuntime().exec(...)`, but guest applications can bypass that helper with `Runtime.exec`, `ProcessBuilder.start`, or native `execve`.

## Required implementation boundary

A reliable implementation must be installed inside each BlackBox guest process after `VirtualRuntime.setupRuntime()` has established the guest package/process identity and before guest Application.onCreate().

The broker contract should be narrow:

- Input: guest package, guest process name, argv array, working directory, environment allowlist.
- Output: virtual process handle with stdin/stdout/stderr, exit status, wait/termination.
- Only the exact virtual `su` command is eligible for the emulated provider.
- No PATH search for host `su`; no host-root fallback; no arbitrary command execution.
- Requests from non-guest processes are rejected.
- Package/process identity must come from BlackBox runtime state, never from caller-supplied strings alone.

## Java process APIs

Hooking `Runtime.exec` alone is not sufficient: Android's implementation delegates to ProcessBuilder and overloads vary by API level. The fork must instrument the common ProcessBuilder start boundary in the guest runtime, with API-level compatibility tests. If the installed hook mechanism cannot safely replace the returned Process object with a pipe-backed virtual Process, it must reject `su` rather than run it on the host.

## Native process APIs

Native `execve`/spawn interception requires ABI-specific linker or libc hooks. The existing `RuntimeHook.cpp` is only a native library loading hook and is not a process hook. Do not add a partial symbol hook and describe it as complete: Android linker namespaces, bionic symbol versions, and 32/64-bit ABIs all matter.

## Acceptance tests

1. Guest app calls `Runtime.exec(["su", "-c", "id"])`: returns virtual identity only.
2. Guest app calls `new ProcessBuilder("su", "-c", "id").start()`: same virtual result.
3. Guest app calls `Runtime.exec("sh", "-c", "su -c id")`: nested `su` is intercepted or rejected; never host-executed.
4. Guest app invokes native process creation for `su`: virtual result or explicit denial.
5. Host app requests root through Kumbau's SuperSU status UI: remains a separate host-root capability and is never reused by guest requests.
6. Provider disabled/unavailable: all guest `su` attempts fail closed.
7. Audit test verifies no process launch targets host `su`.

## Status

This document is an implementation contract, not evidence that hooks have shipped. The current patch series only adds a provider seam to BlackBox ShellUtils. Java ProcessBuilder and native process interception remain unimplemented and untested. Do not enable this feature as production-ready until all acceptance tests pass on supported Android API levels and ABIs.

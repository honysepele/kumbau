# Virtual Root IPC contract (design, not yet implemented)

## Status

This document defines the security boundary for connecting BlackBox guest processes to Kumbau's userspace-only Virtual Root engine. It is a design contract, not evidence that IPC, a Runtime.exec hook, or game compatibility is implemented.

## Module boundary

- The AIDL contract belongs in the BlackBox library module (Bcore), which is already consumed by the Kumbau app.
- Kumbau's app module implements the host-side service and owns VirtualRootEngine.
- Bcore contains only the guest-side client and must not depend on the Kumbau app module.
- The host service must be explicitly non-exported. It must not expose an exported intent action or accept connections from unrelated UIDs.

## Caller identity and authorization

The service must not trust a package name supplied in an IPC parcel.

1. BlackBox's trusted host process creates a process-session record before a guest process is allowed to request virtual-root work. The record binds the guest PID, virtual package, virtual user/profile, and a random session capability.
2. The service checks Binder.getCallingUid() against the Kumbau host UID and Binder.getCallingPid() against a live registered guest-process session.
3. The service resolves the virtual package/profile from that server-side session record. Any package/profile fields in the request are ignored or rejected.
4. Session records are invalidated when the guest process dies; PID reuse must not revive an old session.
5. Each request is checked again against VirtualRootEngine's enabled state and per-app grant.

This protects the service from unrelated applications and prevents callers from choosing another guest package in request data. Android processes under the same application UID are not a strong isolation boundary against malicious code already executing inside that UID; the implementation must document that limitation rather than claim cryptographic isolation from a hostile guest.

## Request/response limits

The interface should accept only a structured request:
- protocol version;
- session-bound request ID;
- operation type;
- bounded argument vector (no arbitrary shell script);
- optional stdin only if a later supported operation requires it.

The response contains:
- request ID;
- exit status;
- bounded stdout and stderr separately;
- explicit status: OK, DENIED, UNSUPPORTED, TIMEOUT, INVALID_REQUEST, INTERNAL_ERROR.

Initial hard limits: 4 KiB total request payload, 256 characters per command argument, 64 KiB combined output, and a 2-second execution deadline. Limits may be tuned only with tests. Do not accept shell metacharacters, pipelines, redirection, command substitution, or arbitrary shell interpreters.

## Fail-closed behavior

- A missing service, dead Binder, invalid session, disabled feature, denied app, unsupported command, malformed request, timeout, or oversized payload returns a nonzero failure.
- A failed virtual request must never call Runtime.exec("su"), ProcessBuilder("su"), ShellUtils, or any host-shell fallback.
- The bridge must never report host UID 0, kernel root, real SELinux state, or real mount privileges. Output must clearly identify emulation.

## Process compatibility and hook scope

A Java Runtime.exec hook must cover the overloads used by the target Android runtime and preserve Process behavior: stdin/stdout/stderr streams, waitFor, timed wait where available, exitValue, destroy, destroyForcibly, and isAlive. The hook must be installed in each guest process before guest Application code executes.

ProcessBuilder and native process-launch APIs are separate paths. The first implementation may support only the documented Java Runtime.exec("su", ...) path, but unsupported paths must fail closed where they can be safely intercepted and must never be advertised as covered. Do not assume a JNI hook for Runtime.nativeLoad intercepts process creation.

## Required tests before enabling by default

### IPC and authorization
- valid live guest session;
- wrong UID;
- unregistered PID;
- stale/dead session and PID reuse;
- caller-supplied package mismatch;
- disabled Virtual Root;
- revoked per-app grant;
- malformed protocol version and request ID.

### Command handling
- supported allowlisted command;
- unsupported command;
- shell metacharacters and embedded newline;
- empty and oversized arguments;
- output truncation;
- timeout and service death.

### Process contract
- su -c id returns bounded stdout and exit 0;
- denied command returns nonzero exit and stderr;
- stdout and stderr remain distinct;
- waitFor and exitValue are stable;
- destroy is safe and idempotent;
- no request path reaches host su.

### Device validation
Run instrumentation tests on every supported Android API level and at least one physical non-rooted device. Then test with a harmless sample app that calls Runtime.exec("su -c id"). A real game test is a separate compatibility gate and must not bypass anti-cheat, DRM, Play Integrity, or other app security controls.

## Current implementation gap

The existing Kumbau VirtualRootBridge is a direct Kotlin helper and is not an IPC service. BlackBox's inspected RuntimeHook hooks native library loading, not Runtime.exec, and its C++ build list does not include RuntimeHook.cpp. No game-level Runtime.exec interception or device test is currently verified.

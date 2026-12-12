# Runtime.exec / LSPlant integration status

## Current safe boundary

Kumbau has a dedicated private Android process, `:virtualroot_test`, declared by
`VirtualRootTestService`. It is owned by Kumbau and is separate from the
application's normal process. Its local Binder endpoint accepts only calls
from Kumbau's own UID and only the narrow Virtual Root test command format.

The test service returns an emulated `Process` backed by
`VirtualRootEngine`. It never invokes the Android host's `su` executable,
never grants host UID 0, and never changes the device's boot, kernel, or system
partition.

## Important: what is not active yet

This is an isolated execution test seam, **not** an installed
`Runtime.exec(String)` interception. LSPlant is not yet linked or initialized.
The app must not report the Runtime.exec hook as active until all of the
following are implemented and verified:

1. Pin a reviewed LSPlant release compatible with the target Android/ART
   versions and supported ABIs.
2. Provide LSPlant's required native inline hook/unhook implementation and ART
   symbol resolvers through `InitInfo`.
3. Initialize LSPlant from JNI in the isolated test process only.
4. Hook only the exact `Runtime.exec(String)` overload in that process, with a
   callback that recognizes only the exact `su` test invocation.
5. Route accepted test requests to the private Virtual Root endpoint; fail
   closed for every other command and never fall back to host `Runtime.exec`.
6. Add device tests for supported Android versions and verify that the hook
   cannot be loaded from the main process or any BlackBox guest/clone process.

LSPlant's public API requires an `InitInfo` containing inline hooker,
unhooker, and ART symbol resolver callbacks; adding only a Maven dependency and
calling `Hook` is not a complete integration. Android/ART compatibility must
be validated on devices before enabling it.

## Security rules

- No hook installation in BlackBox guest processes or cloned third-party apps.
- No global or cross-process Runtime hook.
- No host `su`, shell fallback, ptrace, or arbitrary process access.
- Virtual Root output is emulated and must remain labeled as such.
- If native initialization, authorization, or command validation fails, the
  request fails closed.

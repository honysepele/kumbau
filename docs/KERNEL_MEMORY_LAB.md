# Kernel & Memory Lab

Kumbau's Kernel & Memory Lab provides **unprivileged diagnostics** and a bounded
memory workspace for instrumentation running inside the Kumbau application process.

## What it provides

- Android API level, kernel release string, supported ABIs, app UID/PID.
- Best-effort process memory figures from the current process' own
  `/proc/self/status`.
- Bounded direct-memory regions allocated by `KernelMemoryLab` in the current
  process, with handle-based read, write, list, and release operations.

## Security and platform limits

This is **not** kernel root, a kernel module, a syscall privilege grant, or an
arbitrary process-memory interface. It does not read or write another app's
memory, use ptrace, invoke `process_vm_readv`/`process_vm_writev`, or execute
host `su`. Android's application sandbox remains in force.

The default memory workspace is capped at 8 MiB total and 32 regions per lab
instance. Direct buffers are reclaimed by the runtime after references are
released; `release` drops the lab's handle and accounting immediately.

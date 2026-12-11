# Android Device Compatibility Matrix

This document records verified Kumbau build and device-test evidence. A successful CI build is **not** proof that an Android feature works on a physical device.

## Status definitions
- **PASS** — completed on the recorded device and build.
- **FAIL** — attempted and failed; include reproducible notes.
- **NOT TESTED** — no physical-device evidence recorded.
- **CI PASS** — automated build completed; this does not imply runtime compatibility.

## Physical-device test matrix

No physical-device test results have been supplied yet. Keep entries as NOT TESTED until a tester records the device, Android version, ABI, exact Kumbau commit, and reproducible result.

| Device model | Android version | ABI | Kumbau commit | DNS Defense | WireGuard | BlackBox clone | Notes |
|---|---|---|---|---|---|---|---|
| Not recorded | Not recorded | Not recorded | Not recorded | NOT TESTED | NOT TESTED | NOT TESTED | Awaiting first physical-device report. |

## Feature-specific test record

Record each feature independently. Do not infer one feature's status from another.

| Feature | What to verify | Current evidence |
|---|---|---|
| DNS Defense | VPN permission, tunnel startup, DNS allow/block behavior, stop/restart | NOT TESTED on a physical device |
| WireGuard | Import a test peer configuration, connect/disconnect, route and internet reachability | NOT TESTED on a physical device; never upload private keys or configuration files |
| BlackBox clone | Runtime initialization, host app list, clone install, launch, persistence, removal, host app remains intact | NOT TESTED on a physical device |
| APK import | Import and install a legally distributable single APK; verify actionable failure handling | NOT TESTED on a physical device |
| Virtual Root | Verify only documented userspace emulation behavior; this is not Android host root or kernel root | NOT TESTED on a physical device |
| Game Booster | Verify Android settings shortcuts and reported display/battery diagnostics | NOT TESTED on a physical device |

## CI build evidence

| Workflow | Result | Meaning |
|---|---|---|
| GitHub Actions Android debug build | CI PASS only when the workflow run reports success | Confirms the debug APK compiles and artifact upload completes; does not prove installation or runtime behavior on a device. |

Add a dated workflow run link and commit SHA when recording a specific CI result. Do not copy CI PASS into the physical-device columns.

## How to submit a device test

1. Record the device manufacturer and exact model.
2. Record Android version/build number and ABI (for example, arm64-v8a).
3. Record the Kumbau commit SHA and APK source (workflow run or local build).
4. Run only the feature tests relevant to your report and mark each PASS or FAIL separately.
5. Include concise reproduction steps and sanitized logs. Remove account names, tokens, private keys, personal data, and configuration secrets.
6. Mark anything not attempted as NOT TESTED.

Suggested report:

```text
Date:
Device model:
Android version / build:
ABI:
Kumbau commit:
APK source:
DNS Defense: PASS / FAIL / NOT TESTED
WireGuard: PASS / FAIL / NOT TESTED
BlackBox clone: PASS / FAIL / NOT TESTED
APK import: PASS / FAIL / NOT TESTED
Virtual Root emulation: PASS / FAIL / NOT TESTED
Game Booster shortcuts: PASS / FAIL / NOT TESTED
Reproduction steps / sanitized notes:
```

## Safety and scope

- Do not test with banking apps or important personal data.
- Do not publish copyrighted APKs, private keys, VPN configuration files, access tokens, or personal information.
- Do not describe Virtual Root as real host root, kernel privilege, Magisk, or SuperSU compatibility.
- Do not claim universal compatibility from one device or one successful CI build.
- Do not attempt to bypass DRM, Play Integrity, anti-cheat, or application security controls.

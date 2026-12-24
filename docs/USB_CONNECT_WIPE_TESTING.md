# USB-Connect Wipe: Android OS Limits & Real-Device Verification Matrix

This document covers the security boundaries of DMS's opt-in **USB-Connect Wipe** rule on standard Android devices and provides a repeatable real-device test protocol alongside the automated JVM unit and Robolectric test suites.

---

## Android OS Security Limits

1. **Kernel-Level USB Enumeration Occurs Before User-Space Broadcasts:**
   Android's Linux kernel enumerates USB descriptors, negotiates USB Power Delivery (USB-PD), and binds kernel drivers *before* the OS dispatches `USB_DEVICE_ATTACHED`, `USB_STATE`, or `ACTION_POWER_CONNECTED` to user-space apps. No non-root Android app can prevent kernel-level USB enumeration before a wipe executes.
2. **Full Device Reset Depends on Device Admin & OEM/MDM Policy:**
   Invoking `DevicePolicyManager.wipeData(0)` requires DMS to be an active Device Admin or provisioned Device Owner. Even when active, newer Android builds, managed work profiles, or OEM security policies can deny or delay factory reset calls (`SecurityException`). DMS handles this by **immediately falling back to a zero-trace App Vault wipe** whenever factory reset is unavailable or blocked.
3. **Doze, Deep Sleep & Direct Boot Delivery Delays:**
   Aggressive OEM battery optimization can defer background broadcasts while the phone sleeps, and Android's Direct Boot locks Credential-Encrypted storage until the first unlock after a reboot. DMS mitigates both by mirroring armed USB-Connect Wipe config into **Device Protected Storage** and writing a persistent **Fallback Wipe Queue** entry that drains automatically on `BOOT_COMPLETED`, `USER_PRESENT`, `SCREEN_ON`, app resume, foreground monitor ticks, and WorkManager watchdog runs.
4. **Zero-Trace Log Trade-Off:**
   Zero-trace App Vault wipes destroy the encrypted audit log and audit key alongside vault files so no wipe banner or record remains. While this maximizes deniability, it also removes forensic evidence of accidental triggers or third-party tampering from the owner.

---

## Automated Verification Coverage (CI / Local JVM)

Run all unit and Robolectric tests (Android SDK 36) without an emulator:

```bash
./gradlew :app:testDebugUnitTest
```

Automated test coverage in `app/src/test/java/io/github/c2k27/dms/DmsUsbConnectWipeTest.kt`:
- **Trusted Port & Charger Filter:** AC wall chargers, charging-only USB cables, benign USB-C audio headphones, and allowlisted VID:PID hardware are ignored; USB data host links, ADB activation, untrusted USB HID keyboards, and composite Audio+HID spoofs trigger.
- **Armed & Locked/Screen-Off Gate:** Ignored when disarmed (`OFF` by default), ignored when vault is unlocked and screen is on, triggers when vault is locked or screen/keyguard is locked.
- **Grace Delay & Owner Cancel:** `0s` executes immediately; `3s`/`10s`/`30s` persists deadline and notification; primary owner authentication before deadline cancels cleanly and preserves vault files; overdue unlock after deadline expiry executes the wipe instead of cancelling.
- **App Vault Only Zero-Trace Wipe:** Destroys AndroidKeyStore master key and audit key, deletes local ciphertext blobs, clears Room vault and audit tables, preserves primary PIN, and clears fallback queue.
- **Fallback Wipe Queue (Direct Boot & Sleep):** Direct Boot `USB_DEVICE_ATTACHED` / USB `ACTION_POWER_CONNECTED` while user is locked persists into Device Protected Storage and automatically drains and wipes on wake/unlock.
- **Full Device Reset & OEM-Blocked Fallback:** Active Device Admin dispatches `DevicePolicyManager.wipeData(0)`; inactive Device Admin or `SecurityException` falls back immediately to zero-trace App Vault wipe.
- **Dry-Run Isolation:** Simulated USB host and USB-Connect Wipe dry-run scenarios never modify real vault keys, files, or fallback queue.

---

## Real-Device Verification Protocol (Physical Hardware)

Execute this checklist on a physical test device (never a primary phone with unbacked-up data) before shipping releases:

| # | Scenario | Preconditions | Hardware / Action | Expected Result |
|---|----------|---------------|-------------------|-----------------|
| 1 | Default OFF & Arm Gate | Fresh install, PIN set | Open Protection & Settings -> USB-Connect Wipe | Toggle is `OFF`. Turning ON shows false-trigger warning (cables, cars, hubs, power banks) and keeps Confirm disabled until exact text `ARM USB WIPE` is typed. |
| 2 | Wall Charger Filter | Armed, Vault Only, `10s`, Filter ON, Vault Locked | Plug standard AC wall charger (data lines shorted/absent) | Zero countdown, zero alert, vault untouched. |
| 3 | USB-C Audio Headset | Armed, Vault Only, `10s`, Filter ON, Vault Locked | Plug audio-only USB-C headphones (no HID keyboard) | Zero countdown, zero alert, vault untouched. |
| 4 | Allowlisted USB Accessory | Armed, Filter ON, device ID added in Advanced -> USB Allowlist | Lock vault, plug allowlisted USB device | Ignored cleanly; vault untouched. |
| 5 | Unlocked-Screen Safety Gate | Armed, Vault Only, `10s`, Vault UNLOCKED, Screen ON | Plug PC USB data cable while actively viewing vault | Ignored cleanly (locked/screen-off gate prevents accidental wipe during active use). |
| 6 | PC Data Host + Grace Cancel | Armed, Vault Only, `10s`, Filter ON, Vault Locked | Plug PC USB data cable (MTP/data profile) -> open DMS -> unlock with Primary PIN before `0s` | Countdown notification + Lock Screen crimson banner appear. Primary PIN cancels wipe cleanly; snackbar confirms cancellation; vault files remain intact. |
| 7 | Car / Hub / Power Bank False-Trigger Check | Armed, Vault Only, `10s`, Vault Locked | Plug into smart car infotainment USB port or USB-C hub | If port negotiates USB data, `10s` grace banner appears so user can cancel with primary PIN or biometrics before wipe runs. |
| 8 | App Vault Only Zero-Trace Wipe | Armed, Vault Only, `3s`, Vault Locked, 2 test files inside | Plug PC USB data cable, wait > 3s without unlocking | Countdown finishes, vault keys/files/audit logs wiped cleanly, primary PIN still unlocks an empty vault with zero red warning banners. |
| 9 | Direct Boot / Sleep Fallback Queue | Armed, Vault Only, `0s`, 2 test files inside | Reboot phone (stay on pre-first-unlock screen) -> plug PC USB data cable -> unplug -> unlock phone | Direct Boot queues pending wipe in Device Protected Storage; upon first unlock (`USER_PRESENT` / `BOOT_COMPLETED`), vault wipes immediately before files can be viewed. |
| 10 | Full Device Reset Fallback (Admin OFF) | Armed, Target = Full Device Reset, Device Admin OFF, `3s`, Vault Locked | Plug PC USB data cable, let timer expire | Factory reset is unavailable -> DMS falls back immediately to zero-trace App Vault wipe; phone OS stays intact while vault is destroyed. |
| 11 | Full Device Reset (Admin ON, Dedicated Test Phone ONLY) | Armed, Target = Full Device Reset, Device Admin ACTIVE, `10s`, Vault Locked | Plug PC USB data cable, let timer expire | Android dispatches `DevicePolicyManager.wipeData(0)` factory reset (or on OEM-restricted builds where OS throws `SecurityException`, falls back immediately to zero-trace App Vault wipe). |
| 12 | Dry-Run Sandbox Isolation | Armed, Vault Only, `0s`, 2 test files inside | Open Settings -> Advanced Tools -> Simulation Mode -> run USB-Connect Wipe Dry-Run | Dry-run output reports would-execute policy summary; real vault files, keys, and Fallback Wipe Queue remain 100% untouched. |

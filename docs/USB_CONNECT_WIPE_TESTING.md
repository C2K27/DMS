# USB-Connect Wipe: Limits & Hardware Checklist

## Android OS Limits

1. **Kernel USB Enumeration:** Linux kernel USB enumeration and USB-PD negotiation happen before Android delivers broadcasts to user-space apps.
2. **Device Admin & OEM Policy:** Full Device Reset (`DevicePolicyManager.wipeData(0)`) requires active Device Admin or Device Owner and can be blocked by OEM or MDM policy. When blocked or unavailable, DMS immediately falls back to a zero-trace App Vault wipe.
3. **Sleep & Direct Boot:** Armed settings and pending wipes are mirrored in Device Protected Storage so missed triggers drain on wake, boot, or unlock.
4. **Zero-Trace Logs:** Zero-trace wipes erase vault files, keys, and local logs together, maximizing deniability while removing local records of triggers.

## Physical Device Verification Checklist

Test only on a dedicated test phone with backed-up data:

| # | Scenario | Expected Result |
|---|----------|-----------------|
| 1 | Default OFF & Arm Gate | Toggle defaults to OFF; enabling requires typing `ARM USB WIPE` after false-trigger warning. |
| 2 | Wall Charger / Audio Headset | Ignored when Trusted Port Filter is ON; vault stays intact. |
| 3 | Allowlisted USB Accessory | Ignored cleanly; vault stays intact. |
| 4 | Unlocked Screen Gate | Plugging a PC cable while vault is unlocked and screen is ON does not trigger. |
| 5 | PC Data Host + Grace Cancel | Countdown starts while locked; unlocking with Primary PIN or biometrics before `0s` cancels cleanly. |
| 6 | App Vault Only Wipe | Letting grace timer expire wipes keys, files, and logs; Primary PIN opens a clean empty vault with zero alerts. |
| 7 | Direct Boot Fallback Queue | Plugging a PC cable pre-first-unlock queues a wipe in Device Protected Storage that runs on first unlock. |
| 8 | Full Device Reset Fallback | With Device Admin OFF or blocked by OEM, DMS immediately runs zero-trace App Vault wipe. |
| 9 | Full Device Reset (Admin ON) | Dispatches factory reset on dedicated test device (or falls back to zero-trace vault wipe if OEM blocks it). |
| 10 | Dry-Run Isolation | Simulation Mode dry-run never alters real keys, files, or fallback queue. |

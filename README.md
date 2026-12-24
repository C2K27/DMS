# DMS

![DMS Offline Encrypted Vault](docs/dms-banner.jpg)

Offline, open source Android vault (Android 8.0 to 16) with hardware-backed AES-256-GCM encryption, RAM-only viewers, zero-gallery camera, metadata scrubbing, Duress PIN, and portable `.dmsvault` backups. No internet permission, no accounts, no tracking, and no Google Play Services.

## Install

* **Latest APK:** [Download DMS.apk](https://github.com/C2K27/DMS/releases/latest/download/DMS.apk)
* **Checksum:** [DMS.apk.sha256](https://github.com/C2K27/DMS/releases/latest/download/DMS.apk.sha256)
* **Release Notes:** [Latest GitHub Release](https://github.com/C2K27/DMS/releases/latest)

Download `DMS.apk`, verify the SHA-256 checksum, install, set a local PIN, and test rules safely in Simulation Mode first.

## Core Features

* **Hardware-Backed Vault:** Per-file AES-256-GCM encryption wrapped by AndroidKeyStore (StrongBox/TEE when available) with PIN or biometric unlock.
* **RAM-Only Viewers & Private Capture:** View photos, PDFs, and notes inside DMS; capture photos straight into the vault without touching DCIM/Gallery; scrub EXIF and file metadata on import.
* **Local Containment & Duress:** Inactivity timers, panic lockdown, screen privacy toggles, BadUSB/HID inspection, Duress PIN (separate Decoy Vault vs Silent Wipe), hardened 2-gate lock-screen shake-to-wipe, and opt-in **USB-Connect Wipe** (OFF by default, `ARM USB WIPE` confirmation, `0s`/`3s`/`10s`/`30s` grace delay cancelable by primary PIN or biometrics, Trusted Port/Charger Filter, and Direct Boot Fallback Wipe Queue).
* **Portable Offline Backups:** Export encrypted `.dmsvault` containers (streaming v2 with v1 fallback) to local storage or USB OTG with a 24-word/hex recovery key, backup integrity health checks, and non-destructive restore tests.

## Boundaries & Android OS Limits

* Importing encrypts copies only; DMS cannot silently delete originals stored in other apps.
* **Kernel USB Enumeration Limit:** User-space Android apps cannot reliably block kernel-level USB enumeration, USB-PD negotiation, or low-level hardware exploits before Android delivers USB/power broadcasts to DMS. USB-Connect Wipe is a best-effort user-space layer on top of Android's lock screen and Keystore encryption.
* **Device Admin & OEM/MDM Limits:** Full Device Reset requires active Device Admin or Device Owner provisioning and can still be restricted or blocked by phone makers or MDM policies. Whenever Full Device Reset is unavailable or denied, DMS falls back immediately to a zero-trace App Vault wipe (and queues a fallback wipe in Device Protected Storage if interrupted during sleep or Direct Boot).
* **Zero-Trace Log Trade-Off:** Zero-trace vault wipes erase activity logs along with keys and files, maximizing plausible deniability while also removing local records of tampering or accidental triggers.
* Real-device verification protocol for physical USB ports, hubs, cars, Doze wake, and Device Admin testing is documented in [docs/USB_CONNECT_WIPE_TESTING.md](docs/USB_CONNECT_WIPE_TESTING.md).

## Build

Requires JDK 21 and Android SDK (API 26 to 36):

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleRelease -PdmsDistribution=fdroid
```

## Support (Monero)

<details>
<summary>Show / Hide Monero Donation QR & Address</summary>

<br>

<img src="docs/monero-qr.png" width="220" alt="Monero Donation QR Code" />

```text
84mcKLoCHRAjUugKx7Ru5vQFkU671xZYac8qczU6BLtH4HRsp6JgcE5Zri1YEDgyRo2B2ex739BupUsG5jgdbyVdJt8eCVd
```

</details>

## License

Apache License 2.0

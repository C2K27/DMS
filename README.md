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
* **Local Containment & Duress:** Inactivity timers, panic lockdown, screen privacy toggles, BadUSB/HID inspection inside DMS, and an optional Duress PIN (decoy vault or confirmed key erasure).
* **Portable Offline Backups:** Export encrypted `.dmsvault` containers to local storage or USB OTG with a 24-word/hex recovery key and non-destructive restore tests.

## Boundaries

* Importing encrypts copies only; DMS cannot silently delete originals stored in other apps.
* Unprivileged Android apps cannot block OS-level USB/HID attacks outside DMS, guarantee JVM/ART heap zeroization, or wipe a rooted device.
* Vault erasure destroys DMS keys and encrypted blobs only, never your whole phone.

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

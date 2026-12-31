# DMS

<p align="center">
  <img src="docs/dms-banner.jpg" alt="DMS Offline Encrypted Vault" />
</p>

<p align="center">
  <a href="https://github.com/C2K27/DMS/releases/latest/download/DMS.apk">
    <img src="https://img.shields.io/badge/Download-DMS.apk-00C853?style=for-the-badge&logo=android&logoColor=white" alt="Download DMS.apk" />
  </a>
  <a href="https://github.com/C2K27/DMS/releases/latest/download/DMS.apk.sha256">
    <img src="https://img.shields.io/badge/Verify-SHA--256-1E88E5?style=for-the-badge&logo=gnuprivacyguard&logoColor=white" alt="Verify SHA-256 Checksum" />
  </a>
  <a href="https://f-droid.org/packages/io.github.c2k27.dms/">
    <img src="https://img.shields.io/badge/F--Droid-io.github.c2k27.dms-1976D2?style=for-the-badge&logo=f-droid&logoColor=white" alt="Get it on F-Droid" />
  </a>
  <a href="https://github.com/C2K27/DMS/releases/latest">
    <img src="https://img.shields.io/badge/GitHub-Latest_Release-24292E?style=for-the-badge&logo=github&logoColor=white" alt="Latest GitHub Release" />
  </a>
</p>

100% offline, open-source Android privacy vault (Android 8.0 to 16) with zero internet permission, no accounts, no tracking, and no Google Play Services.

## Features

* **Hardware-Backed Encryption:** Per-file AES-256-GCM wrapped by AndroidKeyStore (StrongBox/TEE when available) with PIN or biometric unlock.
* **Private Capture & Viewers:** RAM-only photo, PDF, and note viewers, direct-to-vault camera, and automatic EXIF/metadata scrubbing.
* **Dead Man's Switch & Duress:** Inactivity timers, panic lockdown, BadUSB/HID inspection, Duress PIN (Decoy Vault or Silent Wipe), 2-gate lock-screen shake-to-wipe, and opt-in **USB-Connect Wipe** (grace timer, Trusted Port Filter, and Direct Boot fallback queue).
* **Offline Backups:** Portable encrypted `.dmsvault` exports with 24-word/hex recovery key and built-in integrity checks.

## Limits

* Importing encrypts copies only; DMS cannot delete originals held by other apps.
* Android user-space apps cannot block kernel-level USB enumeration before broadcasts arrive, and Full Device Reset depends on Device Admin and OEM/MDM policy (DMS falls back immediately to a zero-trace vault wipe if blocked).
* Zero-trace wipes also erase local wipe logs, trading forensic history for deniability.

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

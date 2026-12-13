# DMS (Work in Progress)

![DMS Offline Encrypted Vault](docs/dms-banner.jpg)

DMS is an offline, open source Android app for storing sensitive files and notes safely. It runs on Android 8.0 to 16 and uses no internet, no accounts, no tracking, and no Google Play Services.

This project is still being built, so features and file formats may change.

## Install

* **Direct APK Download:** [Download DMS.apk](https://github.com/C2K27/DMS/releases/latest/download/DMS.apk)
* **GitHub Releases & Checksum:** [View Latest Release](https://github.com/C2K27/DMS/releases/latest) ([DMS.apk.sha256](https://github.com/C2K27/DMS/releases/latest/download/DMS.apk.sha256))

Download the latest APK from GitHub Releases, open it on your phone, and allow your browser to install unknown apps if asked. Open the app, set a PIN, and test things out in Simulation Mode first.

## What it does

* Encrypted vault: Locks imported photos, videos, PDFs, documents, and notes with AES 256 GCM encryption using your phone's hardware keystore, unlocked with your PIN or fingerprint.
* In app viewers: View photos, PDFs, and notes directly inside the app without sending them to external apps. Everything is wiped from memory when you lock or leave the app.
* Private camera and sharing: Take photos straight into the vault without saving them to your public gallery, or share files from other apps into a locked import queue.
* USB attack guard: Checks plugged in USB devices and external keyboards to block automated keystroke attacks and spoofed accessories inside the app.
* Screen privacy: Lets you block screenshots and hide the app preview in your recent apps list.
* Duress PIN: Lets you set a backup PIN that either opens an empty decoy vault or wipes your vault data if you confirm it.
* Metadata removal: Strips location tags, camera details, and file metadata before encrypting.
* Offline backups: Exports encrypted .dmsvault backup files to your phone or a USB drive with a 24 word recovery key.

## Good to know

* DMS only encrypts copies you import into the app, and it cannot silently delete the original files from other apps.
* Standard Android apps cannot block USB attacks aimed at other apps or the lock screen, and cannot protect open data if your phone is already rooted or compromised.
* Wiping the vault only deletes DMS data, never your whole phone.

## Roadmap

* v1.2 (Current): Finishing up the core Android app features and release builds.
* v1.3 (Planned): A simple desktop command line tool for Linux, macOS, and Windows to open and verify .dmsvault backups offline.

## Build it yourself

You need JDK 21 and the Android SDK (API 26 to 36).

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

## License

Apache License 2.0

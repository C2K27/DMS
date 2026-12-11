# DMS (In Progress) 
<img width="2400" height="1792" alt="3492" src="https://github.com/user-attachments/assets/a40f0f27-fba8-4258-b744-7da764ba79c3" />

Offline-first Android security vault with hardware-backed encryption, local threat monitoring, and cryptographic erasure.

## Overview

DMS protects sensitive personal files on Android devices against unauthorized physical access, theft, and tampering without relying on cloud servers, accounts, or network connectivity. All security decisions, cryptographic operations, and audit logs remain strictly local on the device.

## Core Features

- **Encrypted Vault:** Protects photos, videos, documents, and arbitrary files using AES-256-GCM with keys backed by `AndroidKeyStore` (StrongBox/TEE where supported). Automatically strips EXIF, GPS, PDF, and MP4/MOV metadata prior to encryption and randomizes internal vault filenames.
- **Cryptographic Erasure:** Each vault item uses a dedicated wrapped encryption key. Destroying key material renders stored vault data permanently unrecoverable.
- **Offline Signal Monitoring:** Evaluates local device signals (airplane mode duration thresholds, USB data vs. charging connections, ADB debugging state, unexpected reboots, and failed authentication attempts) using a sliding-window risk engine to minimize false positives.
- **Protection Timers & Panic Controls:** Configurable inactivity timers and an immediate Dashboard Panic Button supporting reversible session/vault lockdowns or confirmed cryptographic erasure.
- **Portable Backup & Recovery:** Exports encrypted `.dmsvault` containers via Android's Storage Access Framework for local storage or USB OTG drives, complete with SHA-256 integrity checks and 24-word/hex recovery keys.
- **Simulation & Testing Mode:** Built-in dry-run sandbox to test risk scoring and policy responses safely without affecting live vault data.

## Privacy & Zero-Telemetry Architecture

- **Zero Network Permissions:** `android.permission.INTERNET` is completely absent from the manifest.
- **Zero Proprietary SDKs:** No Google Play Services, Firebase, analytics, crash reporters, or advertising libraries.
- **Encrypted Local Audit Logs:** Stores only generic UTC event codes and risk levels locally with zero personal identifiers or plaintext file paths.

## Technical Limitations

- Standard Android apps cannot execute after being force-stopped, disabled, or uninstalled by the user or OS.
- Full-device factory resets require explicit Device Admin or Device Owner provisioning and are never triggered automatically by passive monitoring rules.
- Cryptographic erasure only destroys keys managed by DMS and cannot delete copies stored externally or in third-party cloud backups.

## Building from Source

DMS compiles cleanly with Gradle on JDK 21:

```bash
# Build F-Droid distribution (includes voluntary donation link)
./gradlew assembleRelease -PdmsDistribution=fdroid

# Build Play distribution (omits external payment links)
./gradlew assembleRelease -PdmsDistribution=play

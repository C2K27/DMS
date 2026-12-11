# DMS — Offline Android Security Vault

DMS is a 100% offline, open-source Android security application (`io.github.c2k27.dms`, Android 8.0–16 / API 26–36) combining a hardware-backed AES-256-GCM encrypted vault, in-app RAM-only photo, PDF, and encrypted note viewers, zero-gallery direct camera capture, Share-to-DMS encrypted import, BadUSB / spoofed USB HID defense, Duress PIN protection, and portable `.dmsvault` encrypted backups.

Zero internet permission. Zero camera permission. Zero accounts. Zero telemetry. Zero proprietary Google Play Services or Firebase SDKs.

---

## Download & Install (Android 8.0 – Android 16)

**Direct APK Download:** [Latest GitHub Release (`DMS-v*-fdroid.apk`)](https://github.com/c2k27/DMS/releases/latest)

### 3-Step Installation
1. Open the [Latest Release](https://github.com/c2k27/DMS/releases/latest) page on your Android device and download `DMS-vX.Y.Z-fdroid.apk` (and optionally `DMS-vX.Y.Z-fdroid.apk.sha256`).
2. Tap the downloaded APK file. If prompted by Android, allow your browser or file manager to **Install unknown apps** once.
3. Open **DMS**, configure your Vault PIN (and optional Biometric unlock, Duress PIN, or Trusted USB hardware allowlist), and test your settings in **Simulation Mode** before arming automatic rules.

### Verify Download Integrity (Optional)
On Linux, macOS, or Termux, verify the downloaded APK against the release checksum before installing:

```bash
sha256sum -c DMS-v1.2.0-fdroid.apk.sha256
```

---

## Key Capabilities

- **Hardware-Backed Encrypted Vault:** Protects imported copies of photos, videos, PDFs, documents, and notes with per-file 256-bit AES-GCM data keys wrapped by an `AndroidKeyStore` master key (StrongBox / TEE when available), gated by `BiometricPrompt` and salted PBKDF2-HMAC-SHA256 PIN verification.
- **In-App RAM-Only Photo, PDF & Note Viewers:** View encrypted photos (`image/*`), render encrypted PDFs (`application/pdf` via Android's native `PdfRenderer` over an immediately unlinked private file descriptor with zero external viewer handoff), and create or edit encrypted `.dmsenc` notes (`text/*`) strictly inside DMS. Plaintext byte arrays and bitmaps are recycled and zeroed on close, lock, or backgrounding (`ON_STOP`).
- **Zero-Gallery Direct Vault Camera & Share-to-DMS Import:** Capture full-resolution photos straight into DMS's private cache via Android's zero-permission `TakePicture` contract, strip EXIF/GPS, seal into AES-256-GCM, and overwrite-delete the temporary capture file—never writing to public DCIM/Gallery. Share files or text from any app into a locked-safe volatile import queue that requires unlock + explicit confirmation before encrypting.
- **BadUSB / Rubber Ducky & Spoofed USB HID Guard:** Inspects attached USB interface classes (`UsbManager`) and external alphabetic keyboards (`InputManager`) to detect spoofed composite accessories (e.g., a BadUSB device disguised as USB-C headphones exposing both `USB_CLASS_AUDIO` and `USB_CLASS_HID` keyboard protocol) and intercepts automated superhuman hardware keystroke injection bursts inside DMS. Ignores ordinary wall chargers, audio-only USB-C headphones, software keyboards, normal human typing, and user-allowlisted hardware (`VID:PID`).
- **Split App-Switcher & Screenshot Privacy Controls:** Independent toggles in Settings for **Hide in App Switcher (Recents)** (Android 13+ native `setRecentsScreenshotEnabled(false)` plus an immediate OLED blackout curtain on pause/focus loss across Android 8.0–16) and **Block Screenshots & Screen Recording** (`FLAG_SECURE`).
- **Duress PIN & Brute-Force Lockout Backoff:** Optional secondary Duress PIN (distinct from primary PIN) defaulting to a plausible empty decoy vault, or opt-in typed `CONFIRM` silent Level 2A cryptographic erasure. Repeated invalid PIN attempts trigger persisted exponential backoff (`5 fails -> 30s`, `8 -> 2m`, `10+ -> 10m`).
- **Automatic Metadata Stripping:** Scrubs EXIF, GPS coordinates, camera tags, timestamps, PDF document info strings, and MP4/MOV `udta` boxes before encrypting into randomized `.dmsenc` files.
- **Quick Settings Lockdown Tile & Vault Search:** Add the **DMS Lockdown** tile to the Android notification shade for one-tap Level 1 lockdown, and filter unlocked vault entries in memory by keyword or file type (`ALL`, `PHOTOS`, `NOTES`, `DOCS`, `VIDEO`).
- **Portable `.dmsvault` Encrypted Backups:** Exports AES-256-GCM encrypted backup containers via Storage Access Framework to local storage or USB OTG drives, with SHA-256 verification, non-destructive restore testing, and 24-word/hex recovery keys.
- **Local Encrypted Audit Log:** Records generic UTC event codes only (no filenames, contacts, GPS coordinates, or plaintext secrets) encrypted at rest with a dedicated keystore key.

---

## Honest Android Security Boundaries

DMS is built within standard Android OS security boundaries and makes no unverifiable claims:
- **Imported copies only:** DMS encrypts copies imported into its private vault; Android's scoped storage prevents apps from silently deleting original files owned by other apps without user confirmation.
- **BadUSB OS sandbox boundary:** DMS protects itself by inspecting USB interfaces, swallowing automated hardware keystroke bursts inside DMS, locking the vault, and alerting immediately. A non-root Android app cannot intercept USB HID keystrokes sent to other apps or the system lock screen.
- **Android 8–12 Recents coupling:** On Android 13+, App-Switcher Recents hiding and Screenshot blocking work independently. On Android 8–12, Android ties system Recents snapshots to `FLAG_SECURE`, so DMS supplements this with an immediate OLED focus-loss privacy curtain.
- **No kernel/OS bypass:** If an attacker controls an unlocked OS with root/exploit access or hardware memory extraction while the vault is actively unlocked, no userspace Android app can defend against the host OS.
- **Standard vs. Device Admin separation:** Level 2A cryptographic erasure destroys DMS's vault master key and encrypted vault files inside DMS only. Full-device factory reset is never enabled silently and remains isolated behind explicit Android Device Admin / Device Owner controls.

---

## Open `.dmsvault` v1 Container Specification

`.dmsvault` backups use a documented, self-contained, open JSON envelope so vaults remain recoverable outside this Android binary:

| Field / Layer | Specification |
| --- | --- |
| Envelope Format | UTF-8 JSON (`format: "DMS_VAULT_CONTAINER"`, `version: 1`) |
| Key Derivation | `PBKDF2WithHmacSHA256`, 210,000 iterations, 16-byte random salt, 256-bit derived key |
| Cipher | `AES-256-GCM` with 12-byte random IV and 128-bit authentication tag |
| Payload Integrity | `SHA-256` hex digest verified prior to decryption/restore |
| Recovery Key | User-entered passphrase or generated 24-word / 256-bit hex recovery key |

---

## Platform Roadmap

- **v1.2 (Current):** Android 8.0–16 native app (BadUSB / spoofed headphone HID guard + allowlist, split App Switcher & Screenshot privacy controls, in-app RAM-only PDF/photo/note viewers, zero-gallery direct vault camera, Share-to-DMS encrypted import, Duress PIN & backoff, Quick Settings tile, monochrome themed icon, automated GitHub Releases APK pipeline).
- **v1.3 (Planned):** Portable desktop `.dmsvault` CLI utility for **Linux, macOS, and Windows** to verify checksums, inspect, decrypt, and create v1 `.dmsvault` encrypted backup containers offline without needing an Android device. (No native iOS app is planned.)

---

## Building from Source

Requires JDK 21 and the Android SDK (`compileSdk 36`, `minSdk 26`).

```bash
# Run local JVM unit tests
gradle :app:testDebugUnitTest

# Build unsigned/debug APK
gradle :app:assembleDebug

# Build signed F-Droid release APK (zero Play/proprietary metadata)
export KEYSTORE_PATH=/path/to/your-release.jks
export STORE_PASSWORD=...
export KEY_PASSWORD=...
gradle test assembleRelease -PdmsDistribution=fdroid --no-daemon
```

### Publishing a GitHub Release
Configure repository secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) in GitHub Settings, then push a version tag:

```bash
git tag v1.2.0
git push origin v1.2.0
```

GitHub Actions automatically runs the test suite, builds `DMS-v1.2.0-fdroid.apk` and `DMS-v1.2.0-fdroid.apk.sha256`, and publishes them to **GitHub Releases**.

---

## Voluntary Support

DMS contains **no ads, no paywalls, no tracking, and no in-app donation buttons**. All features are available to everyone under an open-source license.

If you find DMS useful and want to support ongoing maintenance voluntarily (unlocks no features):
- PayPal: [paypal.me/SiginaXO](https://www.paypal.me/SiginaXO)

---

## License

Licensed under the [Apache License 2.0](LICENSE).

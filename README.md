DMS (Work in Progress)


DMS is an offline, open source Android security app (io.github.c2k27.dms, Android 8.0 to 16) currently in development. It gives you an encrypted vault for files and notes, in app RAM only viewers, direct vault camera capture, USB HID defense, Duress PIN options, and portable encrypted backups.
The app uses no internet permission, no camera permission, no accounts, no tracking, and no Google Play Services or Firebase SDKs.
Download and Install
This project is still a work in progress, so features and file formats may change.
Download the latest APK from GitHub Releases.
 * Download the APK file on your Android device.
 * Open the file and allow your browser or file manager to install unknown apps if prompted.
 * Open DMS, set your Vault PIN, and test your settings in Simulation Mode before turning on automatic rules.
Features
 * Encrypted Vault: Protects imported photos, videos, PDFs, documents, and notes with per file 256 bit AES GCM keys wrapped by an AndroidKeyStore master key, unlocked via biometrics or a salted PBKDF2 PIN.
 * In App RAM Only Viewers: View encrypted photos, PDFs (via Android's native PdfRenderer), and encrypted .dmsenc notes inside DMS without handing files off to external apps. Plaintext data is cleared from memory when you close, lock, or background the app.
 * Direct Vault Camera and Share Import: Take photos straight into DMS's private cache using Android's TakePicture contract, strip EXIF and GPS data, encrypt them, and wipe the temp file without touching your public gallery. You can also share files or text from other apps into a locked import queue.
 * BadUSB and Spoofed USB Guard: Checks attached USB interfaces and external keyboards to catch spoofed devices (like a BadUSB disguised as USB C headphones) and blocks automated keystroke bursts inside DMS. Normal chargers, audio only headphones, software keyboards, normal typing, and allowlisted hardware are ignored.
 * Privacy Controls: Separate settings to hide the app in the App Switcher (using setRecentsScreenshotEnabled(false) on Android 13+ and a black overlay on focus loss) and block screenshots or screen recording (FLAG_SECURE).
 * Duress PIN and Lockout Backoff: Optional secondary Duress PIN that opens an empty decoy vault or triggers cryptographic erasure if you type CONFIRM. Repeated wrong PINs trigger a lockout timer (30 seconds after 5 fails, 2 minutes after 8 fails, and 10 minutes after 10 or more fails).
 * Metadata Stripping: Removes EXIF, GPS tags, timestamps, PDF info strings, and MP4/MOV metadata boxes before encrypting files.
 * Quick Settings Tile and Search: Add the DMS Lockdown tile to your notification shade for quick locking, and filter unlocked files by keyword or type.
 * Portable Backups: Export encrypted .dmsvault backups to local storage or USB OTG drives with SHA 256 checks, restore testing, and 24 word or hex recovery keys.
 * Encrypted Audit Log: Logs basic UTC event codes locally without filenames, contacts, GPS data, or secrets.
Android Security Limits
 * Imported copies only: DMS encrypts copies imported into its vault. Android scoped storage stops apps from silently deleting original files in other apps without your confirmation.
 * BadUSB sandbox: DMS can block automated keystrokes inside itself and lock the vault, but a standard Android app cannot intercept USB keystrokes sent to other apps or the system lock screen.
 * Android 8 to 12 Recents: Older Android versions tie App Switcher previews to FLAG_SECURE, so DMS uses a black privacy overlay when the app loses focus.
 * OS access: No standard Android app can protect unlocked data if an attacker already has root access, OS exploits, or physical memory access while the vault is open.
 * App level wipe only: Cryptographic erasure only destroys DMS's own keys and files. It never triggers a full phone factory reset.
Roadmap
 * v1.2 (In Progress): Core Android 8.0 to 16 app with the encrypted vault, RAM only viewers, direct camera, BadUSB guard, Duress PIN, and automated release builds.
 * v1.3 (Planned): Desktop CLI tool for Linux, macOS, and Windows to inspect, verify, decrypt, and create .dmsvault backups offline. No iOS app is planned.
Building from Source
Requires JDK 21 and the Android SDK (compileSdk 36, minSdk 26).
# Run unit tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug

License
Licensed under the Apache License 2.0.

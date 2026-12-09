# TraceLess 2.0

Formerly PermanentDelete. A free, offline Android free-space privacy utility. No ads, network permission, root requirement, broad storage permission or runtime third-party libraries. Android 8+ (API 26), compile/target API 35. Package ID remains com.permanentdelete.app.

## Features
- Storage dashboard: occupied, reserved and available space; live battery level and temperature.
- Pre-flight checks, 256 MiB diagnostic trial, progress, speed and approximate ETA.
- Single-pass logical writes in private app storage, conservative safety reserve, cancellation and emergency cleanup.
- Low-impact preference adds a 25 ms delay between written chunks; it is not a guarantee of lower heat or energy.
- Local history of up to 50 operations, interrupted-operation journal, cleanup verification and user-selected text export.
- Net device battery percentage change during each recorded operation (not app-specific energy consumption).
- Light, dark and AMOLED themes, larger text, high-contrast setting, accessible dashboard labels.
- English and Spanish main interface; some service messages and report content remain English.
- Privacy and permission explanations.

## Build
Use JDK 17, Gradle 8.9, Android SDK 35 and Android Gradle Plugin 8.7.3.
Run `gradle :app:assembleDebug :app:lintDebug`. CI packages TraceLess-2.0.apk.
The Android build, emulator compatibility and unsigned APK reproducibility are checked by CI; check Actions for actual results. Debug builds may use different signing keys.

## Safety and limitations
Back up important files and avoid other storage-heavy activity. The reserve is at least 5 GiB or 10% of the volume, whichever is greater, plus 64 MiB. Concurrent writers and Android cache eviction can affect available storage. Battery and thermal monitoring are best effort. TraceLess does not guarantee physical flash erasure: controller remapping, TRIM, encryption, reserved blocks, other partitions and backups are outside its control. Cleanup verification confirms only that recognized app-owned temporary entries are absent. A trial does not verify data erasure. An interrupted operation's results are recorded as unknown. Do not use it to erase data required to be retained. For ordinary device resale, back up and follow the manufacturer's factory reset procedure.

## Testing
See tests/ for standalone engine tests and emulator smoke tests. The CI matrix targets APIs 26, 29, 33, 35 and 36, subject to system-image availability. Smoke tests cover installation, dashboard controls and restart, not full-capacity writing or Samsung firmware. API 37 and device-specific testing remain pending. See docs/RELEASE.md for signing, additional validation and distribution prerequisites.

## License
MIT. See LICENSE. Historical test results in TEST-RESULTS.txt and AUDIT.md refer to version 1.1, not all version 2.0 features.

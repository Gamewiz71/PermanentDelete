# TraceLess 1.2.1
Formerly PermanentDelete. The Android application ID is intentionally unchanged (`com.permanentdelete.app`) for update compatibility with APKs signed using the same key.
Native Android source project, Java, no external runtime libraries, no network permission, no ads, no root. Android 8+ (min API 26); compiled configuration API 35. Intended to be compatible with newer Android versions, not tested on a phone.

## Build
Open this directory as an existing Gradle project in Android Studio or a compatible Android build environment (JDK 17, Android SDK Platform 35, Gradle 8.9, Android Gradle Plugin 8.7.3). Sync, then Build > Build APK(s), or run `gradle :app:assembleDebug` from the project directory using an installed Gradle 8.9. The output is `app/build/outputs/apk/debug/app-debug.apk`; you may rename it to TraceLess-1.2.1.apk. Gradle wrapper is not bundled. First build may need network access to download Gradle/plugin dependencies. APK not built in the creation environment because the Android SDK and Gradle are missing.

## What's new in 1.2
- 256 MiB bounded trial to test basic operation before a larger pass.
- Battery minimum 20%, battery temperature guard at 45°C, Android severe thermal warning guard (API 29+). Safety checks repeat during operation and stop with cleanup if a warning occurs.
- Average write speed, estimated remaining time and local last-operation summary. The summary records logical bytes, not verified erasure. No telemetry.
- CI now locates the hosted runner's preinstalled SDK directly; build and device verification remain pending.

## Use
Back up important files. Start one pass, keep the phone charged, and avoid other storage-heavy activity. The app writes random bytes in its private no-backup directory, checking available storage every MiB, then releases the temporary files. A foreground notification and stop action are provided. The safety reserve is the larger of 5 GiB or 10% of the data volume plus 64 MiB. This is a best-effort reserve, not an absolute guarantee against concurrent writes by other apps. If Android kills the process, reopening the app attempts to recover its temporary files. If that fails, use Recover temporary space or clear the app's storage in Android settings. This removes the app's own data only. Android may automatically evict other apps' caches under storage pressure.

## Limits
This is a logical free-space fill, not a physical NAND sanitization tool. The controller may remap writes; spare areas, blocks held by other apps, trash, backups, cloud copies, other partitions and reserved regions are not targeted. Successful completion means bytes were written and temporary files cleaned up, not that old data is unrecoverable. A single pass is used to limit flash wear. No claim of forensic-proof deletion. For ordinary device resale, back up and use the manufacturer's factory reset procedure. Do not erase data you are required to retain.

## Test the standalone write engine
`javac -d /tmp/overwrite-test app/src/main/java/com/permanentdelete/app/WipeEngine.java tests/WipeEngineTest.java && java -cp /tmp/overwrite-test com.permanentdelete.app.WipeEngineTest`
The engine tests simulate reported free space and perform real temporary writes, including a 257 MiB rollover test. See TEST-RESULTS.txt for the results of both suites. Run the extended suite by adding tests/ExtendedWipeEngineTest.java to the javac command and invoking com.permanentdelete.app.ExtendedWipeEngineTest. They do not establish Android compatibility or erasure effectiveness.

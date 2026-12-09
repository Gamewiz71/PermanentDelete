# Version 1.1 review

Three verification stages: source review and corrections; standalone Java engine tests; repeat execution and archive/manifest checks.

Changes: automatic recovery attempt on reopening; pending-start guard; service ownership guard during teardown; notification update exception handling; cancellation and available-space recheck immediately before a write; reject symlink root; do not follow symlinks when deleting temporary entries; fail-closed storage limits; storage statistics error handling; more accurate status and reserve text.

The engine is verified on Linux/JDK 21 using Java 17 target, not Android. Android SDK, Gradle and an Android device/emulator are unavailable in this environment; SDK download could not resolve its host. No Android APK or Android integration test was completed. Tests simulate free-space values rather than fill a real device. Android storage quota, concurrent writers, power interruption, foreground-service lifecycle, notification permissions and manufacturer firmware behavior require device validation. The six-hour dataSync foreground service timeout on Android 15+ is handled by requesting cancellation and stopping the service; cleanup after forced termination can only be retried when the app opens. This does not guarantee physical erase or preservation of other apps' evictable caches.

Device validation before any full pass: back up data; confirm free space and reserve; run on a test device; cancel shortly after starting and verify released storage; repeat with screen locked; test force-stop/reopen and notification permission denied; verify no unexpected storage loss. Do not use the app for data required to be retained.

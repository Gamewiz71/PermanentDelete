# Release and validation checklist

## Signing
The optional Gradle release signing configuration reads a private keystore path and passwords from environment variables. Generate and keep a dedicated release key securely; do not commit it, passwords, or base64 copies. Use the same key for every release. Configure repository Actions secrets TRACELESS_KEYSTORE_B64, TRACELESS_STORE_PASSWORD, TRACELESS_KEY_ALIAS, TRACELESS_KEY_PASSWORD and manually run Signed release APK on main. This requires the owner's key and secrets; none have been generated or configured by this change. Debug APKs signed with a different certificate cannot update a release installation. Keep a secure offline backup of the signing key.

## Validation before distributing
- Require clean Android build and lint; confirm the emulator matrix status.
- Back up a test device. Verify the bounded trial, cancellation in the app and notification, temporary file cleanup and existing file preservation.
- Exercise screen lock, app backgrounding, low battery, thermal warning, denied notification permission, force-stop, interrupted journal recovery and low space.
- Check theme contrast, TalkBack, large fonts, rotation, language, report export and history.
- Validate Android 17/API 37 once a compatible system image or physical device is available; test Samsung devices separately.
- Verify reproducibility with clean independent builds. CI's unsigned comparison is preliminary, not a certification.
- Arrange an independent code/security review; no external auditor has reviewed this version.
- Check license, metadata, name availability and release signing before F-Droid submission. Draft metadata is not an approved listing.

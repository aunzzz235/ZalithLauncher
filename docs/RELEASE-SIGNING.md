# Z3 release signing and safety

The regular push workflow produces debug APKs for testing. The owner-only manual signed release workflow requires a dedicated Android signing keystore. Keep the keystore and its backup outside the public repository. Add these GitHub Actions repository secrets: Z3_KEYSTORE_BASE64, Z3_KEYSTORE_PASSWORD, Z3_KEY_ALIAS, Z3_KEY_PASSWORD. Never post these values in issues, commits, or chat.

Use the same signing identity for all subsequent releases. Android will refuse an update signed by a different key. Back up worlds, settings and other user files before migrating from a debug build. Device-bound encrypted credentials may require signing in again after uninstalling. Existing plaintext account files are encrypted only upon a successful new save; old backups are not encrypted retroactively.

The release workflow verifies the resulting APK and emits a SHA-256 file. Signing and passing the integrity tests do not establish that all code or dependencies are free of malware. Review third-party native binaries and permissions, run device tests, and submit a genuine false-positive review to Google if Play Protect continues to flag the app. Do not disable Play Protect or attempt to evade its checks.

Ely.by and LittleSkin shortcuts use the existing Yggdrasil endpoint-discovery flow; they do not implement browser OAuth. Authentication calls require HTTPS and do not follow redirects. Real provider account tests are required.

## Automatic update APKs

The push workflow now emits `Z3-Launcher-arm64-update.apk` only when all owner signing secrets are configured. Use that artifact consistently. Debug APKs remain test-only and cannot be assumed to update each other. Both workflows use a time-based increasing version code. An already-installed APK signed with a different key cannot be updated in place; obtain the matching original key or back up data and migrate once. Never commit signing secrets.

## Modrinth-only builds and selecting the correct APK

The download browser uses Modrinth only; CurseForge manifest imports are disabled and local supported packs remain available. The push workflow labels unsigned-owner debug artifacts `DEBUG-TEST-ONLY` and emits only the owner-signed APK in an `UPDATE` artifact if signing secrets are configured. Do not mix debug and owner-signed APKs. If the signing key for an installed debug APK is lost, an in-place update is not possible; preserve user data before migrating. The owner must configure the four signing secrets before producing update APKs.

## Production release builds on z3-v2

Push builds on z3-v2 now require owner signing secrets and compile assembleRelease, not a re-signed debug APK. The artifact contains Z3-Launcher-arm64-release.apk, SHA256SUMS.txt and SIGNING-CERTIFICATE.txt (public certificate details). Both workflows use epoch seconds for versionCode, greater than the prior minute-based debug version codes. Keep the same owner key. If a previously installed debug build has a different certificate, back up data before migrating once. Pull requests still use debug test builds without secrets.

## Update compatibility smoke test (build 37 onward)

Install the verified owner-signed build 37 after backing up and migrating from the old debug signing identity, if necessary. Install the next owner-signed release over build 37 without uninstalling. Compare the SHA-256 signer certificate fingerprints in SIGNING-CERTIFICATE.txt and verify that the versionCode increases; the application ID must remain com.zzz.launcher. Confirm that the launcher starts and that worlds, mods, and selected controls remain present. A successful CI build alone is not proof of an on-device update.

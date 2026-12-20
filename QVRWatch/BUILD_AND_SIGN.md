# Offline build and signing

Host: compatible Linux x86_64, Python3 and normal glibc/system libraries. Windows users can use WSL. Tool paths are resolved relative to this bundle, and executable permissions are restored by tools/build.py.

    python3 tools/build.py
    python3 tools/test.py
    python3 tools/build_validation.py

The build compiles both apps from their Java source with ECJ, links actual Android resources/manifests with aapt2, produces DEX with D8, aligns APKs for 16 KiB pages, and signs them using the supplied original PKCS12 identity. There are no third-party app runtime libraries. Python3 is the only additional scripting runtime needed by these commands. Gradle, Android Studio, adb and emulator images are not included or required for this offline build.

## Toolchain included

- Android Build Tools 37.0.0, full supplied directory.
- Android platform android-37.2, including android.jar and supplied platform files.
- ECJ 3.42.0.
- OpenJDK 21.0.13 runtime/compiler modules and wrappers, with legal/configuration files.
- SDK licenses and source-provenance metadata preserved from the original recovery bundle.

## Application identities

| App | Package | Version code | Minimum / target API |
| --- | --- | --- | --- |
| QVR Watch | uk.co.qvr.watch | 1 | 29 / 37 |
| QVR Watch Control | uk.co.qvr.watchcontrol | 1 | 29 / 37 |

The existing app is uk.co.qvr.offline and is not built or replaced by this project. Using the same signing key across these packages does not give them shared storage or the same installation identity. No sharedUserId is declared.

PKCS12: signing/QVR_Modern_Signing_Key.p12. Alias: qvr-modern. Password file: signing/signing-password.txt. The JKS contains the same identity, not a separate key. Certificates and the original signing notes are included. No passwords or private keys are placed in either APK.

Expected certificate SHA-256:
15916b430e10bc5d67b5926e7d8004a469d88e7a31fc3a4d1572b0547edf4be3

The signer invocation enables v1/v2/v3 compatibility. On the Android 10+ verification range, current apksigner reports verification using v3; its printed scheme lines describe the verification path and should not be interpreted as a need for pre-Android-10 installation support.

To update either app, preserve its package and key, increase that app's versionCode and versionName in tools/build.py, then rebuild and retest. Currently both versions are configured centrally in the aapt2 link command in that script. If you introduce per-app versioning, make that explicit in the build configuration and update test.py expectations. Install the new signed APK over the older version of that same app.

## Layout

- project/watch: actual watch source, resources and manifest.
- project/control: actual phone source, resources and manifest.
- project/common: shared recording policy, settings/form/UI and framed Bluetooth transport.
- project/tests: runnable JVM tests of production Policy and Wire.
- project/validation: native Instrumentation source for optional device smoke tests.
- tools: offline build, test, validation-build and archive verification scripts.
- release: the two signed user APKs.
- verification: build logs, host results, hashes, optional device-validation APKs.

Build intermediates are intentionally omitted from the archive; tools/build.py regenerates them. This is a direct-SDK Java project rather than an Android Studio/Gradle project.

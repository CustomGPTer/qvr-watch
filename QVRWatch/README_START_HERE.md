# QVR Watch + QVR Watch Control — 1.0.0-beta1

Built for Jon Jackson on 18 November 2026. Two independent, offline Android apps.

| App | Install on | Package ID |
| --- | --- | --- |
| QVR Watch | Full Android camera watch | uk.co.qvr.watch |
| QVR Watch Control | Android phone | uk.co.qvr.watchcontrol |
| Original QVR (reference only) | Existing phone/device | uk.co.qvr.offline |

These apps are separate installations. They do not replace or share recordings/settings with the original QVR. All are signed with the original qvr-modern key; separate package IDs keep their installation identities distinct. Both new apps have versionCode 1, versionName 1.0.0-beta1, minimum Android 10 (API29), target API37. No internet/account/cloud service is used.

## Install and connect

1. Install release/QVR_Watch_1_0_0_beta1.apk on the WATCH. Install release/QVR_Watch_Control_1_0_0_beta1.apk on the PHONE. These are APKs for full Android, not Apple, Huawei or proprietary fitness-watch platforms.
2. Pair the devices using Android Bluetooth settings. Both need Bluetooth Classic RFCOMM support, not just Bluetooth Low Energy. Pairing and sideloading procedures depend on the watch; no watch has yet been selected by the owner.
3. On the watch, open QVR Watch. Approve Camera and Microphone permissions (or disable sound if microphone permission is refused), Nearby devices where requested, and notifications. Tap Phone control, then select/authorise the paired phone. Only that bonded phone is accepted.
4. On the phone, open QVR Watch Control, approve Nearby devices and notification permissions, choose the paired watch and connect. Start/Stop and Watch settings become available when fresh watch status arrives.
5. You can now operate recording and its settings from the phone, including when the watch screen is off while its armed foreground service remains available. The watch retains a recording/control notification and any required Android camera/microphone indicators. There is no live preview on either device.

Use the watch alone by selecting Camera 1 or Camera 2, then tapping Record and Stop. Camera 2 is disabled when only one recordable camera is exposed. Cameras are shown in the order exposed by the watch OS; the saved camera ID is remembered. At most two exposed recordable cameras are offered.

## Agreed defaults

- Video only, Start/Stop only. No preview, pause, vibration or app sounds.
- Sound ON, with one switch to mute.
- Medium quality, aiming for a supported 720p size. Low aims at 480p, High at 1080p; fallback is chosen from actual camera/H.264 encoder support.
- Duration: Unlimited. Other options: 1, 5, 15, 30, 60 minutes.
- At a finite time limit: stop and save. Settings can enable automatic next-file recording. There is a short save/reopen gap between files; this is not gapless recording. Automatic next-file mode does not override battery/storage limits and has no effect with Unlimited duration.
- Stop and save at 10% battery, even while charging; refuse new recording at/below 10%.
- Stop with approximately 250 MiB free plus 8 MiB headroom for finalisation; free space/battery are checked every two seconds. The file-size guard also reserves this space. Concurrent writes by other apps can affect exact remaining space.
- Settings and camera selection are locked during recording/startup. Local and remote settings are synchronised with a revision guard.
- Continue recording if Bluetooth disconnects. The phone reconnects automatically while its connection service remains running. It never queues/replays an unconfirmed Start/Stop command across disconnection.
- One selected watch per phone controller; one authorised phone on the watch. Devices can be changed from their pairing menus.

## Recordings

Recordings are H.264 MP4, with AAC sound when enabled, saved on the WATCH in Movies/QVR Watch. The recordings list shows duration and size. Tap a recording to Play or Delete. Play uses an installed video player; if none exists, the app explains that one is needed. Delete always asks for confirmation.

Transfer files using an existing watch file manager, supported USB connection or your watch's existing transfer tool. This controller intentionally contains no video transfer, cloud upload or gallery. Files are not copied to the phone by Bluetooth control.

Only finished recordings are published to MediaStore. An unfinished file left by interruption is checked when the watch service next starts: playable files are published; unplayable partial files are removed. Sudden power loss cannot guarantee a recoverable MP4. Export important recordings before uninstalling or clearing app data; ownership/access after reinstall depends on Android.

## Keeping phone control available

Phone control is explicitly enabled from the watch while the app is visible, allowing the camera/microphone foreground service to be armed in accordance with Android's background-start rules. It is not silently started after boot. Following reboot, force-stop, Android's active-app Stop control, permission revocation or an OS/vendor service kill, open the watch app and enable Phone control again. The phone also needs its connection service enabled after it is stopped.

A manufacturer may impose additional power/background restrictions. Do not assume arbitrary full Android watches expose both physical cameras to third-party apps, support RFCOMM, or permit identical screen-off behaviour. Android 10+ is the installation target, not a guarantee for every future Android release or untested watch firmware. Wear OS-only and BLE-only watch support has not been implemented as a separate transport/platform.

## Build, tests and full recovery

The archive contains source for both apps, common code, original signing files (including passwords), offline Linux x86_64 toolchain, build/test scripts, optional on-device validation APKs and handover notes. Keep this private archive secure; distribute the release APKs rather than the recovery bundle.

From this folder on compatible Linux x86_64 with Python 3:

    python3 tools/build.py
    python3 tools/test.py
    python3 tools/build_validation.py

All Java, Android build-tool and platform dependencies needed by these build commands are bundled; no Gradle or network downloads are required. See BUILD_AND_SIGN.md, docs/DEVICE_TESTING.md and HANDOVER_PROMPT.md.

Build/signature/alignment and host-test results are in verification/. No physical watch/phone pairing, camera capture or device UI test was executed here; those require the selected hardware. This is an initial device-testing beta.

Release verification: 281 production policy/transport host assertions and 29 APK/manifest/signing checks passed. A recovery archive was extracted to another folder and both apps were rebuilt with its own tools. Every APK entry matched the release content; ZIP timestamps cause expected whole-file hash differences. See verification/offline-relocated-rebuild.txt.

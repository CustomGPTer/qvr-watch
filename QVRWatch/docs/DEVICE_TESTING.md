# Physical-device acceptance checks

Status: NOT EXECUTED in the build environment. No Android device, emulator, physical Bluetooth link or watch camera was attached. Host transport tests exercise production framing over loopback sockets; they do not prove Bluetooth hardware interoperability.

Use a full Android 10+ watch with camera(s), Bluetooth Classic RFCOMM and a video player, and an Android 10+ phone. Keep existing important recordings backed up. Record the actual watch model, OS/build, cameras visible to the app and phone model before testing.

## Core installation and UI

1. Confirm QVR Watch, QVR Watch Control and original QVR coexist as separate apps.
2. Confirm watch buttons remain reachable on its round/square screen. Check Camera 2 is disabled on a one-camera device.
3. Grant Camera and Microphone permissions, or choose muted recording if Microphone is denied. Check denied/revoked permission messages. Check Nearby devices/notification permissions where present.
4. Make a 15-second local recording from each exposed camera. Stop, find its duration/size in Recordings, play it using the external player, and verify image orientation/audio. Delete a test recording and verify the confirmation dialog.
5. Repeat at Low/Medium/High. Note the actual resolution reported during recording and confirm the saved file is playable. A camera/firmware may advertise a mode that fails in practice; capture the exact error, then try another quality.

## Bluetooth controller

6. Pair devices in system settings. Select the authorised phone in QVR Watch's Phone control menu. Select the paired watch on the phone. Confirm status/battery/free-space/camera update.
7. From the phone: start, wait 15 seconds, stop, and verify playback on the watch. Do not touch the watch for this sequence.
8. Change camera, quality, sound and duration from the phone while idle; verify watch settings agree and remain saved after reopening. Confirm settings are blocked during recording/startup. If settings changed elsewhere, confirm the stale-settings guard asks you to reopen.
9. Start recording, switch the watch screen off, leave for at least two minutes, then stop from the phone. Verify the complete saved recording. Repeat with both screens off, then reopen the phone controller to stop. Required Android indicators/notifications remain visible as the OS dictates.
10. Start recording, move out of range or turn phone Bluetooth off. Verify the watch keeps recording. Reconnect and confirm the controller shows the current recording, then stop. Disconnected controls must be disabled and old commands must not replay.
11. Test changing authorised phone/watch. An unselected bonded phone must not control the watch. Stopping the controller must not stop a watch recording.

## Time, storage and battery

12. Set one minute, next-file OFF. Verify stop/save at the limit. Then set next-file ON, allow two files, and stop. Verify separate playable files and the brief gap between segments. Try Stop close to a segment boundary; no delayed restart should occur after Stop.
13. Verify Unlimited does not roll over based on time. System/encoder/file/storage limits may still end recording.
14. With dispensable test storage, verify start is refused near 250 MiB plus headroom and low-space stop leaves a valid file. Never risk important files for this test.
15. Verify 10% battery start refusal and stop/save threshold, including while charging, without deliberately exhausting the watch.
16. Reboot/force-stop: verify enabling Phone control again is necessary and no recording silently starts. Verify recovery/discard of an interrupted pending file and removal of any orphan MediaStore pending entries.

## Optional instrumentation smoke tests

Build using tools/build_validation.py after tools/build.py. These tests cover production Settings defaults/Android JSON validation and launch-screen text. They do not start recording or pair devices. Run on a test device with the corresponding target app installed and idle. adb is not included in this bundle; use your Android device tools.

Watch:

    adb install -r release/QVR_Watch_1_0_0_beta1.apk
    adb install -r verification/QVR_watch_Validation.apk
    adb shell am instrument -w uk.co.qvr.validation.watch/uk.co.qvr.validation.Smoke

Phone:

    adb install -r release/QVR_Watch_Control_1_0_0_beta1.apk
    adb install -r verification/QVR_control_Validation.apk
    adb shell am instrument -w uk.co.qvr.validation.control/uk.co.qvr.validation.Smoke

No on-device PASS is claimed by merely building the validation APKs. Retain actual instrumentation output and acceptance notes alongside the app versions if testing is performed later.

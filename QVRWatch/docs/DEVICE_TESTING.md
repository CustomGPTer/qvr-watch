# Physical-device acceptance checks

Status: NOT EXECUTED on a physical watch. For 1.0.4-beta4 the watch app was driven on Android 10, 13, 14, 16 and 17 emulators with an emulated camera: recording with and without sound, quick starts and stops, timed files with the screen off, closing during a recording, damaged settings, permission prompts, screen rebuilds, Recordings and deletion. Both apps were also run together over a simulated Bluetooth link. For 1.0.5-beta5 the watch app was driven on Android 10, 13, 16 and 17 emulators with storage almost full, with space freed during a recording, with timed files and with normal recordings. A real Bluetooth link and a real watch camera still need these checks.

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

## Additional checks for 1.0.2-beta2

17. On both round and rectangular screens, use the largest supported font. Check top and bottom controls, cutouts, gesture and three-button navigation, and Settings after rotation.
18. Start with sound off and no microphone permission. Confirm no microphone prompt appears until enabling sound. Deny it, switch sound off and record again.
19. Leave Recordings open during remote Stop. Check automatic refresh, manual refresh, scrolling and resume after playback. Verify pending files can be retried. Use only expendable footage when confirming discard.
20. Rotate each supported lens through all supported display angles. Compare the displayed profile to exported metadata and play the video on another device. Verify supported fallback when a recorder profile fails.
21. Start on one paired watch and select a second before the first connects. Verify name and address, stale dialog rejection and absence of unintended commands. Reconnect to the same watch and verify stale controls are invalidated.
22. Stop during startup, during an automatic transition and during normal capture, from both devices. Confirm the result beside the timer. Confirm smooth timer increments, the storage or battery failure reason at rollover and removal of the local notification when recording is blocked.
23. Disable phone control from the notification and inside the app while recording. Both must leave capture running until Stop.

## Additional checks for 1.0.4-beta4

24. Record one-minute files with next file on, the watch unplugged and its screen off, for at least ten minutes. Compare the start and end of each file with a clock. Every file must play, and the gaps must stay short.
25. Turn Bluetooth off on the phone, or walk out of range, again and again while recording. The watch must keep recording, and the phone must show the real state each time it reconnects.
26. Turn Bluetooth off on the watch, then choose a phone. The button must read "Phone control: not ready" until Bluetooth is back, and the success message must appear only then.
27. While recording, change the authorised phone. The first phone must lose its status straight away and the recording must carry on.
28. Hold Record on the watch, start and stop a recording from the phone, then let go. No extra recording may start.
29. Occupy the camera with another app, press Record and then Stop. Stop must show at once, and nothing may start later when the camera becomes free.
30. Change the text size or language with Settings open and a change not yet saved, on both apps. The change must still be there. On the phone, reconnect to another watch first and check that the draft is refused.

## Additional check for 1.0.5-beta5

31. Fill the watch until about 300 MB is free, then record until it stops by itself. The clip must be in Recordings and play to the end.

## Optional instrumentation smoke tests

Run tools/build_validation.py after tools/build.py. Sign both validation APKs with the same development key as the corresponding test targets. Use the signing procedure in BUILD_AND_SIGN.md with paths build/validation-watch/aligned.apk and build/validation-control/aligned.apk. Name the signed outputs validation-watch.apk and validation-control.apk. Use Android platform-tools adb with the intended device selected. Start with the applications idle.

On the watch run

    adb install -r watch.apk
    adb install -r validation-watch.apk
    adb shell am instrument -w uk.co.qvr.validation.watch/uk.co.qvr.validation.Smoke

On the phone run

    adb install -r control.apk
    adb install -r validation-control.apk
    adb shell am instrument -w uk.co.qvr.validation.control/uk.co.qvr.validation.Smoke

Smoke tests check settings, JSON and launch text. They do not start the camera or connect over Bluetooth. Save actual output with the device model and build information.

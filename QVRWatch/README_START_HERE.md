# QVR Watch and QVR Watch Control 1.0.5-beta5

These offline apps use Android 10 or later (minimum 29, target 37, version code 6).
The original QVR app has a separate package. Install the matching pair for recording-session checks and final save results.

| App | Device | Android package |
| --- | --- | --- |
| QVR Watch | Full Android watch with a camera | uk.co.qvr.watch |
| QVR Watch Control | Android phone | uk.co.qvr.watchcontrol |

## Start recording

1. Install the corresponding signed APK on each device. This archive contains source. See BUILD_AND_SIGN.md to build both apps.
2. To record locally, open QVR Watch, choose a camera, then tap Record. Allow camera access. Sound defaults to on. Allow microphone access to record sound, or switch Record sound off in Settings for silent capture. Use Stop when finished.
3. To use a controller, pair the devices in Android Bluetooth settings. Both must support Bluetooth Classic RFCOMM. Open Phone control on the watch and authorise the paired phone. Allow Nearby devices and notifications when requested.
4. On the phone, choose the paired watch. Check the connected name and address before controlling the camera. Start, Stop and Watch settings require recent watch status. Enable sound locally first if the watch needs microphone permission.
5. Re-enable Phone control from the visible watch app after a reboot, force-stop, revoked permissions or vendor service shutdown. The recorder can continue after disconnection or after Disable phone control. Use Stop explicitly to finish the recording.

Screen-off behaviour, camera support and background operation depend on firmware. The app supports up to two cameras. It offers no preview and no BLE-only transport.

## Settings and recordings

- Default Medium quality aims for 720p. Low aims for 480p and High for 1080p. The app uses the nearest size the camera and H.264 encoder both support, which can be larger than the target on some cameras, checks the frame rate and shows the selected dimensions and nominal rate. Variable lighting may affect actual frames per second.
- Duration defaults to Unlimited. Choose 1, 5, 15, 30 or 60 minutes per file. Automatic next-file recording includes a brief gap between files. Stop cancels the next segment even during that gap. Settings are locked until capture ends. If the stored settings are ever damaged, nothing records until they have been checked and saved again.
- Recording stops at 10% battery or lower, including while charging. Storage protection reserves roughly 250 MiB plus 8 MiB for finalisation. Checks run every two seconds, and the watch ends the clip itself while there is still room to finish it. Other writers can affect available space.
- Saved MP4 files stay in Movies/QVR Watch on the watch, with AAC audio when enabled. Open Recordings to play through an installed player, refresh the list, or confirm deletion. Transfer files separately by USB or a supported file manager.
- A cancelled start produces no saved video. If publication fails, the watch keeps a reference to the pending file and retries on service startup. Open Recordings to retry manually. Discard only after deciding the file is expendable. Unreadable duration alone never triggers deletion. Android can expire pending files and some interrupted MP4s are unrecoverable. Export important clips before uninstalling or clearing app data.
- Check docs/DEVICE_TESTING.md on the target hardware. Host checks simulate service events and transport. Camera capture, physical Bluetooth, screen-off operation, orientation and UI fit still require device testing.

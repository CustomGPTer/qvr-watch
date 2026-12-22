# QVR Watch security

QVR Watch records with a full Android watch's camera, and QVR Watch Control starts and stops it from your phone. This page explains how the two stay private, in plain terms.

## What QVR Watch protects against

- **Anything leaving your devices.** Neither app has internet permission. Videos stay on the watch, in Movies/QVR Watch.
- **Someone else's phone taking control.** The watch only accepts commands from a phone you have paired in Bluetooth settings and then authorised in QVR Watch.
- **Silent recording you can't see.** The watch shows that it is recording, with a notification, while it records.

## Permissions

Watch: camera, microphone (only when sound is on), Bluetooth, notifications and recording in the background. Phone: Bluetooth and notifications. No internet, no location, no adverts and no tracking.

## Check the APK matches this code

Every release is checked automatically: the **Verify release** workflow builds QVR Watch from this source and compares every file inside the published APK with its own build. The only files allowed to differ are the signature files, which only the original signing key can make. You can run the same check yourself with `.github/verify_apk.py`.

## Reporting a problem

If you find a security problem, please email **hello@torusapps.com** with "QVR Watch security" in the subject, rather than opening a public issue. Reports are read by the developer, and confirmed issues are fixed and credited (with your permission) on torusapps.com.

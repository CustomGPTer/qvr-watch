<p align="center"><img src="screens/qvr-watch-icon.svg" width="96" height="96" alt="QVR Watch icon"></p>

<h1 align="center">QVR Watch</h1>

<p align="center"><b>Video recording on a full Android watch.</b><br>A free Android app, in beta. No adverts, no tracking, no internet access.</p>

<p align="center"><a href="https://torusapps.com/qvr-watch/"><b>Download QVR Watch APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/qvr-watch/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/qvr-watch-1.webp" width="220" alt="QVR Watch screen 1"> <img src="screens/qvr-watch-2.webp" width="220" alt="QVR Watch screen 2"> <img src="screens/qvr-watch-3.webp" width="220" alt="QVR Watch screen 3"></p>

## Open source

QVR Watch is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`QVRWatch/`](QVRWatch/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains what it protects against and how.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds QVR Watch from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on QVR Watch by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

Linux or WSL, Python 3, JDK 21, Android SDK Platform 37.2, Build Tools 37.0.0 and ECJ 3.42.0. Link them into a `toolchain` folder, add a signing key of your own, then build both apps:

```
cd QVRWatch
mkdir -p toolchain/sdk/build-tools toolchain/sdk/platforms signing
ln -s $ANDROID_HOME/build-tools/37.0.0 toolchain/sdk/build-tools/37.0.0
ln -s $ANDROID_HOME/platforms/android-37.2 toolchain/sdk/platforms/android-37.2
ln -s /usr/lib/jvm/java-21-openjdk-amd64 toolchain/jdk
curl -L -o toolchain/ecj-3.42.0.jar https://repo1.maven.org/maven2/org/eclipse/jdt/ecj/3.42.0/ecj-3.42.0.jar
echo my-password > signing/signing-password.txt
keytool -genkeypair -storetype PKCS12 -keystore signing/QVR_Modern_Signing_Key.p12 -storepass:file signing/signing-password.txt -alias qvr-modern -keyalg RSA -keysize 3072 -dname CN=Me
python3 tools/build.py
```

Your copy is signed with your own key, so it installs as a separate copy. `.github/verify_apk.py` compares your build with the published APKs.

## About QVR Watch

QVR Watch records with a full Android watch's camera, and QVR Watch Control starts and stops it from your phone. In beta.

### On the watch

- **One-tap recording:** Choose camera 1 or 2 and press Record.
- **Quality:** Low, medium or high, matched to what the camera supports.
- **File length:** Unlimited, or 1 to 60 minutes per file, with an optional next file.
- **Looks after itself:** Stops and saves at 10% battery or when space runs low.

### From the phone

- **Start and stop:** Over Bluetooth, even with the watch screen off.
- **Live status:** Recording time, camera, battery and free space.
- **Settings from afar:** Change the watch's settings without touching it.

### Your recordings

- **Saved on the watch:** Ordinary video files in Movies/QVR Watch.
- **Play or delete:** From the recordings list, with a confirmation before deleting.

> **Please read before you download:** Some uses of QVR Watch can break the law. [What the law says](https://torusapps.com/law/#qvr-watch).

## Download the QVR Watch APK

- **Official download:** [torusapps.com/qvr-watch](https://torusapps.com/qvr-watch/), where you confirm you have read the note above before the APK downloads.
- **Needs:** Android 10 or later. **Works on:** watches.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | No |

Full details: [privacy policy](https://torusapps.com/qvr-watch/privacy/) and [terms of use](https://torusapps.com/qvr-watch/terms/).

---

QVR Watch is developed by Jonathan Jackson, is open source under GPL-3.0, and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.

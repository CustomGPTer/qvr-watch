# QVR Watch and QVR Watch Control 1.0.4-beta4

Both modules use version code 5, minimum API 29 and target API 37. The build compiles against API 36. The source bundle contains neither signing material nor a toolchain. No Gradle installation is required.

## Prepare the host

Use Linux x86-64, Python 3.9+, JDK 17 or 21 with the jdk.compiler module, Android SDK Platform 36 and Android SDK Build-Tools 35.0.0. Use the command-line SDK Manager to install the two Android packages if necessary. Use a JDK on PATH or set JAVA_HOME. Run from the extracted project root.

    export ANDROID_HOME="$HOME/Android/Sdk"
    sdkmanager "platforms;android-36" "build-tools;35.0.0"

For a non-standard SDK layout, set BUILD_TOOLS to the directory containing aapt2, zipalign and lib/d8.jar. Set ANDROID_JAR to the full path of android.jar. The scripts check these paths and Java before compiling.

## Build and check

    python3 tools/build.py
    python3 tools/test.py
    python3 tools/build_validation.py

The first command writes aligned **unsigned** APKs at build/watch/aligned.apk and build/control/aligned.apk. The second runs host transport and policy tests and checks the manifest, ZIP integrity, contents and alignment of both builds. The last command is optional and builds unsigned instrumentation APKs at build/validation-watch/aligned.apk and build/validation-control/aligned.apk.

For additional service regressions provide the external test dependency org.json:json:20260719, for example from a local Maven repository. It is used only on the host.

    python3 tools/service_tests.py "$HOME/.m2/repository/org/json/json/20260719/json-20260719.jar"

That test runs the compiled production watch service, controller and file handling with deterministic Android substitutes, including a delayed Bluetooth connection, stop at a clip boundary and temporary MediaStore errors. The test doubles under project/tests are excluded from both applications.

## Sign independently

Use a private keystore outside this tree. Android requires the existing signing identity to install an update. Keep keystore credentials out of source, scripts and command arguments. The following commands prompt for credentials. Set KEYSTORE to the private path and ALIAS to the signing alias beforehand. The output filenames are local examples.

    BT="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
    for module in watch control
    do
      java -jar "$BT/lib/apksigner.jar" sign --ks "$KEYSTORE" --ks-key-alias "$ALIAS" \
        --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
        --v4-signing-enabled false --out "$module.apk" "build/$module/aligned.apk"
      java -jar "$BT/lib/apksigner.jar" verify --verbose --print-certs --min-sdk-version 24 "$module.apk"
    done

For the original release identity, use the following command with the two signed files in watch, controller order. It verifies the expected certificate fingerprint, v2 and v3 signatures, alignment and equality of application entries against the current unsigned builds.

    python3 tools/test.py --signed watch.apk control.apk

A different development key produces a different identity. Use a separate test device or profile and respect LICENSE and NOTICE when distributing changes. See docs/DEVICE_TESTING.md for the optional instrumentation procedure.

## Source archive

    python3 tools/create_archive.py

This packages project Java/XML, Python build and test scripts, licence notices, documentation and a SHA-256 inventory. Run python3 tools/verify_archive.py inside the extracted archive to check that inventory. Keep the original keystore, passwords and backups separate.

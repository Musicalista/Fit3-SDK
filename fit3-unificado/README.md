# Fit3 Unificado

Android companion app for the Samsung Galaxy Fit3. It combines offline maps, a Bluetooth LE throughput test, a firmware updater, and an Application Hub manager in one interface.

| Tab | What it does |
| --- | --- |
| **Maps** | Search for a place or open **Draw area on map**. Pan or zoom the map, select **Draw area**, drag a rectangle, and select **Save offline map** to build and export a `.f3m` file. You can also send a generated map to a compatible watch. |
| **Cast** | Connect to Cast Probe and measure how many bytes the watch receives over Bluetooth LE. The results show phone submission rate, watch receive rate, sequence gaps, and the fastest packet size confirmed by the watch. Live screen mirroring requires a receiver with a display protocol. |
| **Flash** | Use the original Fit3 Flash module to check, transfer, and install a compatible firmware package. This tab also contains the original NuttX tools. |
| **Apps** | Use the Application Hub manager to list, install, or remove `.f3x` apps on the watch. |

## Set up Cast Probe

The bundled receiver targets Galaxy Fit3 firmware `R390XXU0AZA3` with a compatible Application Hub. Open the Hub once on the watch. In the Android app, use **Cast → Save watch app (.f3x)**, then **Apps → Install app** to select the exported file. Open **Cast Probe** on the watch. On the phone, return to **Cast**, select **Connect**, and run the speed test.

The Android sender requests high connection priority, a larger ATT MTU and the 2M PHY. It uses a dedicated Bluetooth thread, reuses packet buffers, and submits the next write as soon as Android reports the previous one. The test compares payloads up to 244, 495 and 512 bytes, subject to the negotiated MTU. Read the watch receive rate in the report when comparing devices. Bluetooth hardware, firmware, and interference affect measured speeds.

## Build from source

You need a JDK, Python 3.8+, Android SDK Platform 34, Android SDK Build Tools 34, and Apktool. The app runs on Android 8.0 or newer.

Put these three input APKs in `local-inputs/`, or pass their paths directly. They supply the existing Maps, Flash and Apps implementations. The Cast sender is built from the Java source in this repository.

- `fit3maps-1.1.apk`
- `fit3flash-1.1.0.apk`
- `fit3-apps-v0.1 _1_.apk`

Export the tools and provide a local signing keystore. The build can also use Eclipse ECJ through the optional `ECJ_JAR` environment variable.

```sh
export ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
export BUILD_TOOLS="$ANDROID_SDK_ROOT/build-tools/34.0.0"
export APKTOOL_JAR=/path/to/apktool.jar
read -rs -p "Keystore password " FIT3_KEYSTORE_PASSWORD
export FIT3_KEYSTORE_PASSWORD
mkdir -p build
./build.sh \
  local-inputs/fit3maps-1.1.apk \
  local-inputs/fit3flash-1.1.0.apk \
  "local-inputs/fit3-apps-v0.1 _1_.apk" \
  /path/to/signing.p12 \
  build/fit3-unificado.apk
unset FIT3_KEYSTORE_PASSWORD
```

For a local development build, you can create a keystore with `keytool -genkeypair -keystore local-inputs/development.p12 -alias fit3 -keyalg RSA -keysize 3072 -validity 3650`. Use the same key for subsequent updates to an existing installation.

The build assembles the Java wrapper and Cast module, translates the Apps module to English, and packages, aligns, signs, and verifies the final APK. The signing key and input APKs stay local. GitHub Releases can host a signed APK separately from the source archive.

## Repository layout

- `src/` contains navigation, the Android Cast sender, and the offline-map area selector.
- `assets/` includes Cast Probe for the watch, Leaflet and the Silkscreen font.
- `localization/` contains the English Apps translation and its build script.
- `stubs/` declares the original Maps signatures used at compile time. The final APK runs the implementation from the Maps input APK.

Map tiles and data are credited to OpenStreetMap contributors. The vendored Leaflet and Silkscreen license texts are under `assets/`.

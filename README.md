# 🦁 MD Gallery

Personal-use Android gallery: AMOLED black, blue accents, customizable floating bottom bar.
Kotlin · Jetpack Compose · Material 3 · Hilt · Paging 3 · DataStore · Coil.

**Status:** all planned features are written but not yet compiled. See `docs/ROADMAP.md` for what's included, what was changed from the original spec, and next steps.

## Download APK
Open the **Actions** tab → latest *Build APK* run → artifact `md-gallery-apk`.
Tagged pushes (`v1.0.0`) also attach the APK to a GitHub Release.

## Install
Unzip the artifact, then either `adb install md-gallery-*.apk` or open the APK on your phone and allow "Install unknown apps".

## Build locally
```
gradle wrapper --gradle-version 8.9   # once, to generate the wrapper
./gradlew assembleDebug
```
Needs JDK 17 and Android SDK 35.

## Signing
Debug-signed with the AGP auto-generated debug key. No keystore, no secrets. Fine for sideloading on your own devices; **not** for the Play Store.

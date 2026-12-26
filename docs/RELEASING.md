# Prepare a release

The first standalone version is staged as `1.0.0`, Android version code `1`. Publishing is manual. The GitHub build workflow runs checks without signing or uploading an APK.

## 1. Prepare the source

1. Confirm the package is `tv.elengi.launcher`. For subsequent versions, increase `versionCode` and update `versionName` in [app/build.gradle](../app/build.gradle).
2. Update [CHANGELOG.md](../CHANGELOG.md) with the release date, compatibility notes and known issues. Commit those changes before tagging.
3. Run the following from the repository root using JDK 17 and Android SDK 34. On Windows use `.\gradlew.bat`.

```sh
./gradlew clean testReleaseUnitTest lintRelease assembleDebug assembleRelease
```

## 2. Sign locally

Use Android Studio **Build → Generate Signed App Bundle or APK → APK**, choose the app module and release variant, and select a private keystore outside the repository. For the first release, create a dedicated key and make a secure backup. All future updates need that same signing identity.

Alternatively, put Android SDK Build Tools 34.0.0 on PATH and use the following commands. Replace the keystore path and alias. Let the tools prompt for passwords. Gradle has already aligned the unsigned APK.

```sh
apksigner sign --ks /absolute/path/to/elengi.jks --ks-key-alias elengi --out elengi-tv-1.0.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose --print-certs elengi-tv-1.0.0.apk
aapt dump badging elengi-tv-1.0.0.apk
```

Confirm the package, version, Android 8 minimum and signing certificate. Save the certificate fingerprint and R8 mapping from `app/build/outputs/mapping/release/mapping.txt` privately for future support.

## 3. Check the signed build

Follow [Install Elengi TV](INSTALL.md) on a target TV. Check Home, app selection, reordering, the clock, toolbar access, and returning from an app. Reopen Home and confirm the saved layout. For updates, install over the previous signed release and check settings retention.

Generate a SHA-256 digest of the final signed APK using `sha256sum elengi-tv-1.0.0.apk` or `Get-FileHash .\elengi-tv-1.0.0.apk -Algorithm SHA256`.

## 4. Publish when ready

Push the reviewed source to your GitHub repository. Create a release from the matching commit with tag `v1.0.0`, attach the signed APK and checksum, and copy the relevant changelog section into the release notes. Include the tested device and any firmware limitations. Review the draft before publishing. Keep keystores, passwords and local configuration private.

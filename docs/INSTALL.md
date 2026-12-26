# Install Elengi TV

Start with a TV running Android 8.0 or later and a working remote. Keep your existing launcher enabled so you can switch back.

## Choose a build

| Build | Application ID | Where to get it |
| --- | --- | --- |
| Release | `tv.elengi.launcher` | A signed APK attached by the maintainer to a GitHub release |
| Debug | `tv.elengi.launcher.debug` | [Build from source](../README.md#build-your-own) |

If the Releases page has no APK yet, use the debug instructions. GitHub's source ZIP contains the project files. An APK named `app-release-unsigned.apk` needs [signing](RELEASING.md) before installation.

The earlier personal build uses `com.gathin.tvhome`. These packages can coexist. Each has separate preferences, so select your Home apps again after switching.

## Try a signed release

1. Download the APK and compare its SHA-256 digest with the one listed for the release. On Windows use `Get-FileHash .\elengi-tv-1.0.0.apk -Algorithm SHA256`. On Linux use `sha256sum elengi-tv-1.0.0.apk`.
2. With Android Platform Tools installed, enable debugging on your own TV and authorize your computer. Run `adb devices`. If more than one device is attached, add `-s SERIAL` after `adb` in every device command.
3. Run these commands from the download directory, substituting the actual filename.

```sh
adb install -r elengi-tv-1.0.0.apk
adb shell am start -n tv.elengi.launcher/com.gathin.tvhome.MainActivity
```

4. Check that the D-pad, Settings and Inputs work. Press Home and select Elengi TV if your firmware offers a chooser. Some TVs expose this under Settings → Apps → Default apps → Home app. If neither option exists, open Elengi TV from your installed apps.
5. Turn debugging off when finished.

## Updates and recovery

Install a newer APK signed with the same key using `adb install -r`. If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, check the signing certificate and package before proceeding. Removing an installation also removes its preferences.

To switch back, choose your previous Home app in Settings or clear Elengi TV's defaults and press Home. Confirm the previous launcher opens before removing Elengi TV through Settings → Apps. If Home selection is unavailable, keep the original launcher enabled and consult the TV manufacturer's instructions.

## Common questions

- **No apps on Home** — Hold OK to reopen the checklist. Right opens All apps.
- **An app is missing from the grid** — Check that it is enabled, has a TV launch activity, and is outside the [configured exclusions](CONFIGURATION.md).
- **Settings opens a different panel** — The launcher uses device handlers. Their destinations vary by firmware.
- **The component name looks different from the package** — The installed ID is specific to Elengi TV. The Java activity retains its upstream namespace.

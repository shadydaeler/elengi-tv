# Elengi TV

A remote-first Android TV launcher. Pick the apps you want on Home, scroll through them with the D-pad, and press OK to launch. Each app brings its own background color.

![Elengi TV Home with a vertical app dial, a deep red Netflix backdrop and a glass clock](docs/images/home.png)

**Android TV 8.0+** · **Java 17** · **MIT** · **No Internet permission**

[Installation](docs/INSTALL.md) · [Configuration](docs/CONFIGURATION.md) · [Release notes](CHANGELOG.md) · [Contributing](CONTRIBUTING.md)

## Home

The selected app stays at the top of the dial. Two previews show what comes next. The background takes its tint from the selected banner or icon, including artwork from newly installed apps. The clock uses fixed digit positions so the date stays put when the minute changes.

| Choose apps for Home | Organize All apps |
| --- | --- |
| ![Checklist showing which apps appear on Home](docs/images/selection.png) | ![Full-screen four-column app grid](docs/images/all-apps.png) |
| Hold **OK** on Home. Toggle apps with **OK** and finish with **Back**. | Press **Right** from Home. Hold **OK** on a tile, move it with the arrows, and press **OK** to save. |

## Remote controls

| On this screen | Press | Result |
| --- | --- | --- |
| Home | Up / Down | Cycle through your selected apps |
| Home | OK | Launch the selected app |
| Home | Left | Focus Inputs, Wi-Fi and Settings |
| Toolbar | Left / Right, then OK | Choose and open a shortcut |
| Toolbar | Down | Return to the dial |
| Home | Right | Slide into the 4 × 3 app grid |
| All apps | Arrows / OK | Browse or open an app |
| All apps | Menu | Show more actions on supported remotes |
| All apps or checklist | Back | Return to Home |

Home follows the order in All apps. Unchecking an app removes it from the dial and keeps it in All apps. If you uncheck everything, hold OK on Home to choose apps again.

## Make Elengi TV your Home screen

Install a signed APK and set it as the default Home app from your computer. Replace `SERIAL` with your TV's entry from `adb devices`.

```sh
python3 tools/install.py --serial SERIAL --apk elengi-tv-1.0.0.apk --replace-home
```

The installer saves the previous Home and checks that Elengi TV opens. See [replacement and recovery](docs/INSTALL.md#replace-the-default-home-app) for the optional stock launcher disable mode, debug builds and the restore command.

## Build your own

Install JDK 17, Android SDK Platform 34 and Build Tools 34.0.0. Open the repository root in Android Studio or set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n tv.elengi.launcher.debug/com.gathin.tvhome.MainActivity
```

On Windows use `.\gradlew.bat` in PowerShell. See the [installation guide](docs/INSTALL.md) for signed APKs, updates and restoring your previous Home app.

## Compatibility and privacy

The interface shown here was developed on a Sharp AQUOS TVX22A running Android 14. The screenshots come from the development build. Input switching, remote keys and default Home selection depend on the TV firmware. The custom dial uses English labels. Date and time follow the device locale.

Elengi TV stores your selection, sorting and last-opened times on the TV. See [Privacy](PRIVACY.md) for optional Android services and [Security](SECURITY.md) for reporting issues.

<details>
<summary>See the same Home screen with another app selected</summary>

![Blue background sampled from CloudStream artwork](docs/images/home-blue.png)

</details>

## Project origins

Elengi TV is an independent fork of the launcher in [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv). This repository contains the Android launcher. The original project's TV cleanup tools are available upstream.

[MIT license](LICENSE) · [Credits and asset licenses](NOTICE.md) · [Maintainer release guide](docs/RELEASING.md)

# Install Elengi TV

Start with a TV running Android 8.0 or later and a working remote. Choose [a trial installation](#try-a-signed-release) or [replace the default Home app](#replace-the-default-home-app).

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

## Replace the default Home app

Use this option to make the remote's Home button open Elengi TV. The [installer](../tools/install.py) saves the previous Home before installation, starts Elengi TV, checks foreground focus, requests the Android Home role and verifies the result. It requires Python 3.9+ and Android Platform Tools on your computer. No Python packages are needed.

Run these commands from the repository root. Replace `SERIAL` with the exact entry from `adb devices`, for example the address and port of an authorized wireless connection. If needed, run `adb connect HOST:PORT` first. On Windows you can use `py -3` in place of `python3`. If ADB is outside PATH, add `--adb "C:\Android\Sdk\platform-tools\adb.exe"`.

### 1. Identify the current Home

```sh
python3 tools/install.py --serial SERIAL --status
```

Use the owner profile and finish Android setup first. If Android shows a launcher chooser, select your previous launcher as the default so there is a specific Home to restore.

### 2. Choose one installation mode

**Install and make Elengi TV the default** on firmware that supports Android's Home selection command:

```sh
python3 tools/install.py --serial SERIAL --apk elengi-tv-1.0.0.apk --replace-home
```

This leaves the previous launcher enabled. Use this mode to switch from the earlier `com.gathin.tvhome` build. Your old layout stays with that installation. Review your choices in the new Home checklist.

**Install and disable the stock launcher** if your TV requires the previous launcher to be disabled. Choose this mode on the initial switch:

```sh
python3 tools/install.py --serial SERIAL --apk elengi-tv-1.0.0.apk --replace-home --disable-stock
```

This additionally runs `pm disable-user` for the previous Home on user 0 after Elengi TV is confirmed as Home and in focus. It verifies Home again afterward. This option is limited to single-profile devices where the active Home is `com.google.android.apps.tv.launcherx`, `com.google.android.tvlauncher` or `com.google.android.leanbacklauncher`. A TV that refuses the initial Home change will trigger recovery. The installer leaves setup services and other packages alone.

For an existing installation, omit `--apk`. For the debug build, add `--debug` and use `app/build/outputs/apk/debug/app-debug.apk`. To install an update without changing the Home preference, pass the APK without either replacement flag.

### 3. Check the physical remote

Press Home from another app and check Settings and Inputs. Some firmware intercepts the remote even when Android reports the correct default. The Sharp AQUOS development setup also used the optional **Home button** accessibility service for its Settings key. If needed, enable it under Accessibility for Elengi TV and test with the real remote. Avoid having both the old and new key helpers active. The installer does not grant accessibility access.

### Restore the previous Home

Keep the recovery file under `~/.elengi-tv/` on the same computer. It stores the previous Android component and whether stock disabling was requested. Keep ADB connected during the switch. If verification fails, the installer attempts recovery automatically. After an interruption or for a later rollback, reconnect the same TV and run:

```sh
python3 tools/install.py --serial SERIAL --restore
```

This re-enables the saved stock package when applicable and restores the saved Home. It removes the recovery file after verification. If you enabled an accessibility helper manually, undo that setting separately. Check Home before removing either launcher, then turn off debugging.

If the computer is unavailable, the first line of the saved file is the previous `PACKAGE/ACTIVITY`. Substitute that entire value below. Run the enable command only for a stock package disabled during installation.

```sh
adb -s SERIAL shell pm enable --user 0 PACKAGE
adb -s SERIAL shell cmd package set-home-activity --user 0 PACKAGE/ACTIVITY
adb -s SERIAL shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
```
## Updates and recovery

Install a newer APK signed with the same key using `adb install -r`. If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, check the signing certificate and package before proceeding. Removing an installation also removes its preferences.

To switch back, choose your previous Home app in Settings or clear Elengi TV's defaults and press Home. Confirm the previous launcher opens before removing Elengi TV through Settings → Apps. If Home selection is unavailable, keep the original launcher enabled and consult the TV manufacturer's instructions.

## Common questions

- **No apps on Home** — Hold OK to reopen the checklist. Right opens All apps.
- **An app is missing from the grid** — Check that it is enabled, has a TV launch activity, and is outside the [configured exclusions](CONFIGURATION.md).
- **Settings opens a different panel** — The launcher uses device handlers. Their destinations vary by firmware.
- **The component name looks different from the package** — The installed ID is specific to Elengi TV. The Java activity retains its upstream namespace.

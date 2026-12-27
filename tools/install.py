"""Install Elengi TV and optionally switch the current TV owner's Home app."""
import argparse
from pathlib import Path
import re
import subprocess
import sys
import time

HOME = ("-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME")
ACTIVITY = "com.gathin.tvhome.MainActivity"
STOCK = {"com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx",
         "com.google.android.leanbacklauncher"}
COMPONENT = re.compile(r"[A-Za-z0-9_.]+/[A-Za-z0-9_.]+")


def run(*args):
    try:
        result = subprocess.run([options.adb, "-s", options.serial, *args], timeout=120,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                encoding="utf-8", errors="replace")
    except subprocess.TimeoutExpired as error:
        raise RuntimeError("ADB timed out. Check the TV connection.") from error
    output = result.stdout.strip()
    if result.returncode:
        raise RuntimeError(output or "ADB command failed")
    return output


def shell(*args):
    return run("shell", *args)


def valid_home(component):
    return (COMPONENT.fullmatch(component) and not component.startswith("android/")
            and "setupwizard" not in component.lower() and "setupwraith" not in component.lower())


def resolve():
    output = shell("cmd", "package", "resolve-activity", "--brief", "--user", "0", *HOME)
    component = output.splitlines()[-1].strip() if output else ""
    if not valid_home(component):
        raise RuntimeError("Choose a default Home on the TV and finish setup before switching.")
    return component


def package(component):
    return component.split("/")[0]


def check_focus(component):
    prefix = package(component) + "/"
    for _ in range(8):
        time.sleep(0.5)
        windows = shell("dumpsys", "window")
        if re.search(r"mCurrentFocus=.*\s" + re.escape(prefix), windows):
            return
    raise RuntimeError("Could not verify foreground Home: " + component)


def verify_home(component):
    if package(resolve()) != package(component):
        raise RuntimeError("Android did not select " + component)
    shell("am", "start", "-W", "--user", "0", *HOME)
    check_focus(component)


def select_home(component):
    response = shell("cmd", "package", "set-home-activity", "--user", "0", component)
    if "Success" not in response and package(resolve()) != package(component):
        raise RuntimeError("Home selection refused: " + response)
    verify_home(component)


def recovery_path():
    # Key the backup to the TV, even when its wireless ADB address changes.
    identity = shell("settings", "--user", "0", "get", "secure", "android_id")
    if not re.fullmatch(r"[0-9a-fA-F]{8,16}", identity):
        raise RuntimeError("Could not identify the TV for recovery.")
    return Path.home() / ".elengi-tv" / (identity + ".home")


def restore(path):
    if not path.is_file():
        raise RuntimeError("No saved Home for this TV on this computer.")
    lines = path.read_text(encoding="utf-8").splitlines()
    if len(lines) != 2 or not valid_home(lines[0]) or lines[1] not in ("keep", "disable"):
        raise RuntimeError("Invalid Home backup.")
    previous, mode = lines
    if mode == "disable":
        if package(previous) not in STOCK:
            raise RuntimeError("Unexpected stock package in backup.")
        shell("pm", "enable", "--user", "0", package(previous))
    select_home(previous)
    path.unlink()
    print("Restored Home:", previous)


def main():
    if shell("am", "get-current-user") != "0":
        raise RuntimeError("Switch to the TV owner profile (user 0) first.")
    if options.restore:
        return restore(recovery_path())
    if options.status:
        print("Current Home:", resolve())
        return

    target = "tv.elengi.launcher" + (".debug" if options.debug else "") + "/" + ACTIVITY
    if options.replace_home:
        previous = resolve()
        print("Current Home:", previous)
        if package(previous) == package(target):
            raise RuntimeError("Already Home. To update, run the installer without --replace-home.")
        path = recovery_path()
        if path.exists():
            raise RuntimeError("Existing backup found. Use --restore before another switch.")
        if options.disable_stock:
            if package(previous) not in STOCK:
                raise RuntimeError("Unrecognized stock launcher. Use --replace-home alone.")
            users = shell("pm", "list", "users")
            if users.count("UserInfo{") != 1:
                raise RuntimeError("Disabling stock requires a single Android profile.")
        path.parent.mkdir(parents=True, exist_ok=True)
        with path.open("x", encoding="utf-8") as backup:
            backup.write(previous + "\n" + ("disable" if options.disable_stock else "keep") + "\n")
        print("Saved recovery file:", path)

    try:
        if options.apk:
            output = run("install", "-r", str(options.apk.resolve()))
            if "Success" not in output:
                raise RuntimeError("Installation failed: " + output)
        output = shell("am", "start", "-W", "--user", "0", "-n", target)
        if "Status: ok" not in output or "Error:" in output:
            raise RuntimeError("Could not open Elengi TV: " + output)
        check_focus(target)
        if options.replace_home:
            select_home(target)
            if options.disable_stock:
                stock = package(previous)
                shell("pm", "disable-user", "--user", "0", stock)
                if "package:" + stock not in shell("pm", "list", "packages", "-d", "--user", "0").splitlines():
                    raise RuntimeError("Stock launcher was not disabled.")
                verify_home(target)
            print("Home is now", target)
        else:
            print("Opened", target)
    except (RuntimeError, OSError, KeyboardInterrupt):
        if options.replace_home:
            print("Switch incomplete. Restoring the previous Home...", file=sys.stderr)
            try:
                restore(path)
            except (RuntimeError, OSError) as error:
                print("Automatic recovery failed:", error, file=sys.stderr)
                print("Reconnect and run --restore. Backup:", path, file=sys.stderr)
        raise


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Authorized device shown by adb devices")
    parser.add_argument("--adb", default="adb", help="Path to Android Platform Tools adb")
    parser.add_argument("--apk", type=Path, help="Install a signed Elengi APK before opening it")
    parser.add_argument("--debug", action="store_true", help="Target the .debug package")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--replace-home", action="store_true", help="Save and replace the current Home")
    mode.add_argument("--restore", action="store_true", help="Return to the saved Home")
    mode.add_argument("--status", action="store_true", help="Show the active Home without changing it")
    parser.add_argument("--disable-stock", action="store_true", help="Also disable a recognized stock Home")
    options = parser.parse_args()
    if options.disable_stock and not options.replace_home:
        parser.error("--disable-stock requires --replace-home")
    if (options.restore or options.status) and (options.apk or options.debug):
        parser.error("--restore and --status take only connection arguments")
    if options.apk and not options.apk.is_file():
        parser.error("APK file not found")
    try:
        main()
    except (RuntimeError, OSError) as error:
        sys.exit(str(error))

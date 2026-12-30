"""Local USB checks for the separate Eyes debug install. Default to read-only preflight."""

import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

if __package__:
    from .phone_checks import foreground_user, robot, strict_starts
else:
    from phone_checks import foreground_user, robot, strict_starts


PACKAGE = "studio.app.phonecheck"
COMPONENT = PACKAGE + "/studio.app.StudioActivity"


def find_adb():
    name = "adb.exe" if os.name == "nt" else "adb"
    direct = shutil.which(name)
    if direct:
        return direct
    directories = [Path(os.environ[k]) for k in ("ANDROID_SDK_ROOT", "ANDROID_HOME") if os.environ.get(k)]
    directories.extend([Path.home() / "Library/Android/sdk", Path.home() / "Android/Sdk"])
    if os.environ.get("LOCALAPPDATA"):
        directories.append(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk")
    for root in directories:
        candidate = root / "platform-tools" / name
        if candidate.is_file():
            return str(candidate)
    raise RuntimeError("Android Platform Tools nahi mile. Tester se computer setup karwayein.")


def adb_command(executable, seconds=60):
    def run(*args):
        try:
            proc = subprocess.run([executable, *args], capture_output=True, timeout=seconds)
        except (OSError, subprocess.TimeoutExpired):
            raise RuntimeError("ADB unavailable. Cable aur phone connection check karein.") from None
        if proc.returncode:
            raise RuntimeError("ADB command failed. Sirf ek unlocked USB test phone connect karein.")
        return proc.stdout.decode("utf-8", errors="replace").strip()

    return run


def select_phone(run):
    # Pin a transport for the entire check. Reconnecting a different handset must abort the run.
    lines = run("devices", "-l").splitlines()
    devices = [line.split() for line in lines[1:] if line.strip()]
    if not lines or lines[0].strip() != "List of devices attached" or len(devices) != 1:
        raise RuntimeError("Sirf ek USB test phone connect karein. Emulator aur wireless ADB band rakhein.")
    fields = devices[0]
    if fields[1:2] == ["unauthorized"]:
        raise RuntimeError("Phone unlock karein. Sirf apne trusted computer ka USB debugging prompt allow karein.")
    if fields[1:2] != ["device"]:
        raise RuntimeError("Phone offline hai. Cable reconnect karke phone unlock karein.")
    serial = fields[0]
    requested = os.environ.get("ANDROID_SERIAL")
    if requested and requested != serial:
        raise RuntimeError("Selected phone USB device se match nahi karta. Test start nahi hua.")
    ids = [s.removeprefix("transport_id:") for s in fields[2:] if s.startswith("transport_id:")]
    if len(ids) != 1 or not re.fullmatch("[1-9][0-9]*", ids[0]):
        raise RuntimeError("ADB transport missing. Android Platform Tools update karein.")
    if ":" in serial or serial.startswith("emulator-") or run("-d", "get-serialno") != serial:
        raise RuntimeError("Physical USB phone verify nahi hua.")

    def adb(*args):
        return run("-t", ids[0], *args)

    for prop in ("ro.kernel.qemu", "ro.boot.qemu"):
        if adb("shell", "getprop", prop) not in ("", "0"):
            raise RuntimeError("Emulator ko physical test ke liye use nahi kar sakte.")
    abis = adb("shell", "getprop", "ro.product.cpu.abilist").split(",")
    if not {"arm64-v8a", "armeabi-v7a"}.intersection(abis):
        raise RuntimeError("ARM Android test phone chahiye.")
    return adb


def check_install(adb, user):
    # The dedicated identity avoids force-stopping a player's app, a release or a benchmark build.
    details = adb("shell", "dumpsys", "package", PACKAGE)
    package_names = re.findall(r"^\s*Package \[([^\]]+)\]", details, re.M)
    if set(package_names) != {PACKAGE}:
        raise RuntimeError("Eyes test app nahi mili. Tester se alag phonecheck debug build install karwayein.")
    flags = re.findall(r"^\s*(?:pkgFlags|flags)=\[([^\]]*)\]", details, re.M)
    if not any("DEBUGGABLE" in value.split() for value in flags):
        raise RuntimeError("Test app debug build verify nahi hui. App start nahi ki.")
    foreground_user(adb, user)
    activity = adb("shell", "cmd", "package", "resolve-activity", "--brief", "--user", user, "-a",
                   "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", PACKAGE)
    if activity.splitlines()[-1:] != [COMPONENT]:
        raise RuntimeError("Eyes launcher verify nahi hua. App start nahi ki.")


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("--guide", action="store_true", help="Choose a check interactively after preflight")
    parser.add_argument("--starts", action="store_true", help="Restart only the test app ten times")
    parser.add_argument("--robot", action="store_true", help="Play mini in the test app and update its test save")
    args = parser.parse_args()
    if args.guide and (args.starts or args.robot):
        parser.error("Use --guide alone.")
    adb = select_phone(adb_command(find_adb()))
    user = foreground_user(adb)
    print("USB Android phone connected.")
    check_install(adb, user)
    print("Eyes phonecheck debug app ready. No game tests run yet.")
    if args.guide:
        print("1  Test app 10 baar restart hogi. Last-played badal sakta hai (P13.03)")
        print("2  Mini ko auto-play karna hai. Test save badlega (P13.13)")
        choice = input("1 ya 2 likhkar Enter dabayein. Sirf Enter se band hoga. ").strip()
        if not choice:
            return
        if choice not in {"1", "2"}:
            raise RuntimeError("Invalid choice. Koi test start nahi hua.")
        args.starts, args.robot = choice == "1", choice == "2"
        check_install(adb, user)
    if args.starts:
        print("P13.03 running. Screen unlocked rakhein.", flush=True)
        times = strict_starts(adb, PACKAGE, user)
        print("P13.03 10/10 launches, no detected faults. TotalTime ms", *times, flush=True)
    if args.robot:
        print("P13.13 Mini auto-play running. Screen unlocked rakhein.", flush=True)
        revealed = robot(adb, PACKAGE, user)
        print("P13.13 EPISODE_ENDED. Revealed", revealed)


if __name__ == "__main__":
    try:
        main()
    except RuntimeError as error:
        sys.exit(f"STOP  {error}")
    except (KeyboardInterrupt, EOFError):
        sys.exit("STOP  Check cancelled.")

#!/usr/bin/env python3
"""One screen, held open for ten minutes: what does it take from the phone?

python3 tools/device/screen_health.py film <package>          the screen stands open already, ANDROID_SERIAL names the phone
python3 tools/device/screen_health.py film <package> 60       a first look of one minute, which proves nothing

Reads what the phone itself says: dumpsys meminfo, gfxinfo, media.resource_manager and battery. A report without the field we look for is "not
measured", never a zero. The limits stand in docs/book3/screens.toml. Exit code 0 when all are kept, 1 when one is not, 2 when one is not measured.
A cable charges the phone, so the battery needs adb over Wi-Fi. A room draws on its own surface: its frames come from tools/device/bench-3d.sh.
"""
import json
import re
import sys
import time
import tomllib
from pathlib import Path

if __package__:
    from .phone_ready import adb_command, find_adb
else:
    from phone_ready import adb_command, find_adb

ROOT = Path(__file__).resolve().parents[2]
SECONDS, PAUSE = 600, 20
REPORTS = {
    "memory": ("dumpsys", "meminfo", "{pid}"),
    "decoders": ("dumpsys", "media.resource_manager"),
    "battery": ("dumpsys", "battery"),
}
# Up to Android 11 the line says TOTAL, since 12 TOTAL PSS.
PSS = re.compile(r"^\s*TOTAL(?: PSS)?:\s+(\d+)\s+TOTAL (?:SWAP|RSS)", re.M)
CODEC = re.compile(r"(?:non-)?secure-codec/\S*video-codec\S*:\[(\d+)\]")
FRAMES = re.compile(r"^Total frames rendered: (\d+)", re.M)
SLOWEST = re.compile(r"^95th percentile: (\d+)ms", re.M)
KIB_PER_MB = 1024


def only(pattern, text):
    """The one number that a report has, or None: two of them are as bad as none."""
    found = pattern.findall(text)
    return int(found[0]) if len(found) == 1 else None


def memory(text):
    kib = only(PSS, text)
    return kib / KIB_PER_MB if kib else None


def decoders(text, pid):
    """Video decoders of this process. No process at all in the report means a form we do not know."""
    if "Processes:" not in text:
        return None
    of_process = re.split(r"^\s*Pid: (\d+)\s*$", text.split("Processes:", 1)[1], flags=re.M)
    own = "".join(part for number, part in zip(of_process[1::2], of_process[2::2]) if number == str(pid))
    return sum(map(int, CODEC.findall(own)))


def frames(text):
    """A screen that stood still has drawn nothing, and then the phone still prints a percentile."""
    drawn = only(FRAMES, text)
    return only(SLOWEST, text) if drawn else None


def battery(before, after):
    """Percent of a full battery between two reports. The level alone is too coarse, so it is the counter in millionths of an ampere hour."""
    fields = [dict(re.findall(r"^\s*([A-Za-z ]+): (\S+)\s*$", text, re.M)) for text in (before, after)]
    powered = [[value for name, value in one.items() if name.endswith("powered")] for one in fields]
    if not all(values and set(values) == {"false"} for values in powered):
        return None
    try:
        counters = [int(one["Charge counter"]) for one in fields]
        level = int(fields[0]["level"])
    except (KeyError, ValueError):
        return None
    return (counters[0] - counters[1]) * level / counters[0] if counters[0] > 0 and counters[1] > 0 else None


def numbers(looks, drawn, pid):
    """The worst of all [looks] at the phone. One look without a number makes the whole line unknown."""
    kept = {"memory_mb": [memory(look["memory"]) for look in looks], "decoders": [decoders(look["decoders"], pid) for look in looks]}
    worst = {name: None if None in values else max(values) for name, values in kept.items()}
    return {**worst, "frame_ms": frames(drawn), "battery": battery(looks[0]["battery"], looks[-1]["battery"])}


def judge(line, found):
    """[(name, number or None, limit, word)] for the four limits of a [line] in screens.toml."""
    words = {name: "not measured" if number is None else "passed" if number <= line[name] else "failed" for name, number in found.items()}
    return [(name, number, line[name], words[name]) for name, number in found.items()]


def watch(adb, package, seconds, wait=time.sleep, clock=time.monotonic):
    """The reports of the phone while the screen stands. Stops when the app was started again in between."""
    if adb("shell", "getprop", "ro.kernel.qemu") == "1":
        raise RuntimeError("An emulator says nothing about a phone.")
    pid = adb("shell", "pidof", "-s", package)
    if not pid.isdigit():
        raise RuntimeError("The app does not run. Open the screen first.")
    adb("shell", "dumpsys", "gfxinfo", package, "reset")
    looks, end = [], clock() + seconds
    while True:
        looks.append({name: adb("shell", *(part.format(pid=pid) for part in command)) for name, command in REPORTS.items()})
        left = end - clock()
        if left <= 0:
            break
        wait(min(PAUSE, left))
    drawn = adb("shell", "dumpsys", "gfxinfo", package)
    if adb("shell", "pidof", "-s", package) != pid:
        raise RuntimeError("The app was started again in between. These numbers are worth nothing.")
    return looks, drawn, pid


def main(name, package, seconds=SECONDS):
    lines = {line["id"]: line for line in tomllib.loads((ROOT / "docs/book3/screens.toml").read_text(encoding="utf-8"))["screen"]}
    if name not in lines:
        raise RuntimeError(f"No line for '{name}'. There are: {', '.join(lines)}.")
    adb = adb_command(find_adb())
    looks, drawn, pid = watch(adb, package, int(seconds))
    phone = {key: adb("shell", "getprop", prop) for key, prop in {"model": "ro.product.model", "android": "ro.build.version.release"}.items()}
    result = judge(lines[name], numbers(looks, drawn, pid))
    for key, number, limit, word in result:
        print(f"{word:13}{key:10} {'-' if number is None else round(number, 1)} of at most {limit}")
    path = ROOT / f"build/reports/device/screen-{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"screen": name, "seconds": int(seconds), **phone, "found": {key: number for key, number, _, _ in result}}) + "\n")
    words = {word for _, _, _, word in result}
    return 1 if "failed" in words else 2 if "not measured" in words else 0


if __name__ == "__main__":
    try:
        sys.exit(main(*sys.argv[1:]))
    except RuntimeError as error:
        sys.exit(f"STOP  {error}")

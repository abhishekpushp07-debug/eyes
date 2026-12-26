"""Observe debug starts and the mini robot through a device-bound adb callable."""

import re
import time


def _read(adb, *args):
    try:
        return adb(*args).strip()
    except RuntimeError:
        raise RuntimeError("Device command failed") from None


def _start(adb, package, *extras):
    component = package + "/studio.app.StudioActivity"
    # Stop first so even a reused PID cannot contribute logs from the previous run.
    if _read(adb, "shell", "am", "force-stop", package):
        raise RuntimeError("Could not confirm stop")
    since = _read(adb, "shell", "date", "+%s.%N")
    if not re.fullmatch(r"[1-9][0-9]{9}\.[0-9]{9}", since):
        raise RuntimeError("Missing device timestamp")
    output = _read(adb, "shell", "am", "start", "-W", "-n", component, *extras)
    fields = {}
    for line in output.splitlines():
        if line == "Complete":
            continue
        key, sep, value = line.partition(":")
        if not sep or key in fields or key not in (
            "Starting", "Status", "LaunchState", "Activity", "TotalTime", "WaitTime", "ThisTime"
        ):
            raise RuntimeError("Unexpected launch report")
        fields[key] = value.strip()
    if (
        fields.get("Status") != "ok"
        or fields.get("LaunchState") != "COLD"
        or fields.get("Activity") != component
        or not re.fullmatch(r"[1-9][0-9]{0,8}", fields.get("TotalTime", ""))
    ):
        raise RuntimeError("Cold activity start not confirmed")
    pid = _read(adb, "shell", "pidof", package)
    if not re.fullmatch(r"[1-9][0-9]{0,6}", pid):
        raise RuntimeError("Missing or ambiguous app process")
    time.sleep(1)
    return int(fields["TotalTime"]), since, pid


def _observe(adb, package, since, pid):
    logs = _read(adb, "logcat", "-d", "--pid=" + pid, "-T", since, "-v", "epoch", "-v", "usec", "*:V")
    if _read(adb, "shell", "pidof", package) != pid:
        raise RuntimeError("App process changed")
    if re.search(r"StrictMode|FATAL EXCEPTION|Fatal signal|Abort message|ANR in ", logs, re.I):
        raise RuntimeError("StrictMode or app failure detected")

    seen = False
    markers = []
    for line in logs.splitlines():
        if line.startswith(("--------- beginning of ", "--------- switch to ")):
            continue
        record = re.fullmatch(r"([0-9]{10}\.[0-9]{6}) +([0-9]+) +[0-9]+ +([VDIWE]) +([^:]*): (.*)", line)
        # Compare equal-width epoch times at logcat precision, rejecting boundary ties.
        if not record or record[1] <= since[:-3] or record[2] != pid:
            raise RuntimeError("Unverified app log")
        seen = True
        if record[5] == "title ready" or record[5].startswith("world hash"):
            markers.append((record[3], record[4].rstrip(), record[5], record[1]))
    if not seen:
        raise RuntimeError("Missing app log")
    return markers


def strict_starts(adb, package):
    samples = []
    for _ in range(10):
        elapsed, since, pid = _start(adb, package)
        _observe(adb, package, since, pid)
        samples.append(elapsed)
    return samples


def robot(adb, package):
    _, since, pid = _start(adb, package, "--es", "studio.debug.title", "mini", "--ez", "studio.debug.play", "true",
                           "--es", "studio.debug.policy", "FIRST", "--el", "studio.debug.seed", "1")
    for _ in range(60):
        markers = _observe(adb, package, since, pid)
        if any(event[2].startswith("world hash") for event in markers):
            if (
                len(markers) != 2
                or markers[0][:3] != ("I", "Studio", "title ready")
                or markers[1][:2] != ("I", "Studio")
                or markers[0][3] >= markers[1][3]
            ):
                raise RuntimeError("Ambiguous robot result")
            end = re.fullmatch(r"world hash [0-9a-f]{64} revealed seq ([1-9][0-9]{0,17}) EPISODE_ENDED", markers[1][2])
            if not end:
                raise RuntimeError("Robot did not finish the episode")
            return int(end[1])
        time.sleep(0.5)
    raise RuntimeError("Robot completion timed out")

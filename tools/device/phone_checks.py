"""Observe debug starts and the mini robot through a device-bound adb callable."""

import re
import time


def _read(adb, *args):
    try:
        return adb(*args).strip()
    except RuntimeError:
        raise RuntimeError("Device command failed") from None


def foreground_user(adb, expected=None):
    user = _read(adb, "shell", "am", "get-current-user")
    if not re.fullmatch(r"0|[1-9][0-9]{0,4}", user) or int(user) > 21474:
        raise RuntimeError("Invalid foreground user")
    if expected is not None and user != expected:
        raise RuntimeError("Foreground user changed")
    return user


def _start(adb, package, user, *extras):
    if not isinstance(user, str):
        raise RuntimeError("Missing pinned user")
    component = package + "/studio.app.StudioActivity"
    # Stop first so even a reused PID cannot contribute logs from the previous run.
    foreground_user(adb, user)
    if _read(adb, "shell", "am", "force-stop", "--user", user, package):
        raise RuntimeError("Could not confirm stop")
    since = _read(adb, "shell", "date", "+%s.%N")
    if not re.fullmatch(r"[1-9][0-9]{9}\.[0-9]{9}", since):
        raise RuntimeError("Missing device timestamp")
    foreground_user(adb, user)
    output = _read(adb, "shell", "am", "start", "--user", user, "-W", "-n", component, *extras)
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


def _observe(adb, package, user, since, pid):
    logs = _read(adb, "logcat", "-d", "--pid=" + pid, "-T", since, "-v", "epoch", "-v", "usec", "*:V")
    if _read(adb, "shell", "pidof", package) != pid:
        raise RuntimeError("App process changed")
    foreground_user(adb, user)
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
            markers.append(record)
    if not seen:
        raise RuntimeError("Missing app log")
    return markers


def strict_starts(adb, package, user):
    samples = []
    for _ in range(10):
        elapsed, since, pid = _start(adb, package, user)
        _observe(adb, package, user, since, pid)
        samples.append(elapsed)
    return samples


def robot(adb, package, user):
    _, since, pid = _start(
        adb, package, user, "--es", "studio.debug.title", "mini", "--ez", "studio.debug.play", "true",
        "--es", "studio.debug.policy", "FIRST", "--el", "studio.debug.seed", "1",
    )
    ready = None
    for _ in range(60):
        markers = _observe(adb, package, user, since, pid)
        # Each dump covers the entire launch. A ready record must persist unchanged.
        if ready is not None and (not markers or markers[0].string != ready):
            raise RuntimeError("Robot start evidence changed")
        if markers:
            if (
                len(markers) > 2
                or markers[0][5] != "title ready"
                or any(event[3] != "I" or event[4].rstrip() != "Studio" for event in markers)
            ):
                raise RuntimeError("Ambiguous robot result")
            ready = markers[0].string
        if len(markers) == 2:
            end = re.fullmatch(r"world hash [0-9a-f]{64} revealed seq ([1-9][0-9]{0,17}) EPISODE_ENDED", markers[1][5])
            if not end or markers[0][1] >= markers[1][1]:
                raise RuntimeError("Robot did not finish the episode")
            return int(end[1])
        time.sleep(0.5)
    raise RuntimeError("Robot completion timed out")

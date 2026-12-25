"""Kill a live mini player. Every launch continues where the previous process died."""

import random
import re
import subprocess
import sys
import time
from typing import NamedTuple


class Frame(NamedTuple):
    event: str
    inputs: int
    digest: str
    revealed: int
    elapsed: int


def observations(log, token, launch):
    frames = []
    for line in log.splitlines():
        fields = line.split()
        if len(fields) < 3 or fields[0] != token or fields[2] != str(launch):
            continue
        if fields[1] == "FAIL":
            raise RuntimeError(line)
        _, event, _, count, digest, seq, elapsed = fields
        if not re.fullmatch("[0-9a-f]{64}", digest):
            raise ValueError("Invalid world hash")
        frames.append(Frame(event, int(count), digest, int(seq), int(elapsed)))
    return frames


def verify(frames, killed_ms, after):
    shown = [f for f in frames if f.event in ("AFTER", "BEFORE")]
    if not shown or shown[-1].inputs < 1 or after.event != "AFTER":
        raise RuntimeError("Missing active checkpoint")
    last = shown[-1]
    # A rename may win the race against force-stop before its acknowledgement is displayed.
    expected = last
    if after.inputs == last.inputs + 1:
        expected = next((f for f in reversed(frames) if f.event == "NEXT" and f.inputs == after.inputs), last)
    if (after.inputs, after.digest) != (expected.inputs, expected.digest):
        raise RuntimeError(f"Lost or changed inputs: {last} -> {after}")
    floor = max([shown[0].revealed] + [f.revealed for f in shown if f.elapsed <= killed_ms - 2000])
    if after.revealed < floor:
        raise RuntimeError(f"Reveal {after.revealed} predates the two-second limit at {floor}")


def play(adb_tool, application, token):
    def adb(*args):
        return subprocess.check_output([adb_tool, *args], text=True)

    def read():
        return observations(adb("logcat", "-d", "-v", "raw", "-s", "StudioKill:I", "*:S"), token, launch)

    def wait_for(ready):
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            frames = read()
            if frames and (ready(frames) or frames[-1].event == "ENDED"):
                return frames
            time.sleep(0.1)
        raise RuntimeError("No progress from mini")

    passes = 0
    before = None
    try:
        for launch in range(60):
            adb("shell", "am", "start", "-W", "-n", application + "/studio.app.StudioActivity",
                "-a", "studio.app.action.KILL_TEST", "--es", "run", token, "--ei", "round", str(launch),
                "--ez", "fresh", str(before is None).lower())
            if before is not None:
                first = wait_for(lambda frames: frames[0].event == "AFTER")[0]
                if first.event == "ENDED":
                    # Completed episodes compact the whole journal. Sample another live interval.
                    adb("shell", "am", "force-stop", application)
                    before = None
                    continue
                verify(before, killed_ms, first)
                passes += 1
                print(f"Round {passes} PASS {first.inputs} {first.digest} {first.revealed}", flush=True)
                if passes == 20:
                    print("20/20 durable checkpoints matched")
                    return
            wait_for(lambda frames: any(f.event == "BEFORE" and f.inputs > 0 for f in frames))
            time.sleep(random.uniform(0.05, 3.0))
            # /proc/uptime and Android's elapsedRealtime both include deep sleep.
            uptime = adb("shell", "cat /proc/uptime && am force-stop " + application)
            killed_ms = int(float(uptime.split()[0]) * 1000)
            before = read()  # Only now is the last visible frame known.
            if not before:
                raise RuntimeError("Missing log after force-stop")
            if before[-1].event == "ENDED":
                before = None
        raise RuntimeError("Too few live intervals")
    except (RuntimeError, ValueError, subprocess.CalledProcessError) as exc:
        sys.exit(f"Round {passes + 1} FAIL {exc}")
    finally:
        adb("shell", "am", "force-stop", application)


if __name__ == "__main__":
    play(*sys.argv[1:])

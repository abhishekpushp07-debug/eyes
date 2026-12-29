"""Kill a live mini player. Every launch continues where the previous process died. The places come from a seed, so that a failure can be had again."""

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


def places(seed, answers, most=3):
    """The answers of an episode after which season_run.py has the app killed. Never the last one: behind it the app goes on to the next episode."""
    inside = range(1, answers)
    return sorted(random.Random(seed).sample(inside, min(most, len(inside))))


def parse_frame(fields):
    if fields[1] == "FAIL":
        raise RuntimeError("Device reported a checkpoint failure")
    if len(fields) != 7 or fields[1] not in {"AFTER", "BEFORE", "NEXT", "ENDED"}:
        raise ValueError("Invalid checkpoint event")
    _, event, _, count, digest, seq, elapsed = fields
    if not re.fullmatch("[0-9a-f]{64}", digest):
        raise ValueError("Invalid world hash")
    if not all(re.fullmatch("[0-9]+", value) for value in (count, seq, elapsed)):
        raise ValueError("Invalid checkpoint counter")
    return Frame(event, int(count), digest, int(seq), int(elapsed))


def observations(log, token, launch):
    frames = []
    shown = pending = None
    for line in log.splitlines():
        fields = line.split()
        if len(fields) < 3 or fields[0] != token or fields[2] != str(launch):
            continue
        frame = parse_frame(fields)
        if frames and (frame.event == "AFTER" or frames[-1].event == "ENDED" or frame.elapsed < frames[-1].elapsed):
            raise RuntimeError("Out-of-order checkpoint")
        if frame.event == "NEXT":
            if pending or not shown or frame.inputs != shown.inputs + 1 or frame.revealed != shown.revealed:
                raise RuntimeError("Ambiguous input prediction")
            pending = frame
        elif frame.event != "ENDED":
            # A display can repeat while a submitted input is being saved.
            if shown and frame.inputs != shown.inputs:
                if not pending or (frame.inputs, frame.digest) != (pending.inputs, pending.digest):
                    raise RuntimeError("Unexpected input acknowledgement")
                pending = None
            elif shown and frame.digest != shown.digest:
                raise RuntimeError("World changed without input")
            shown = frame
        frames.append(frame)
    return frames


def uptime_ms(report):
    # Linux prints uptime and idle time in centiseconds. A float can round 2.01 s down to 2009 ms.
    match = re.fullmatch(r"([0-9]+)\.([0-9]{2})[ \t]+[0-9]+\.[0-9]{2}", report.strip())
    if not match:
        raise ValueError("Invalid uptime")
    return int(match[1]) * 1000 + int(match[2]) * 10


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
        raise RuntimeError("Lost or changed inputs")
    floor = max([shown[0].revealed] + [f.revealed for f in shown if f.elapsed <= killed_ms - 2000])
    if after.revealed < floor:
        raise RuntimeError(f"Reveal {after.revealed} predates the two-second limit at {floor}")


def play(adb_tool, application, token, seed=None):
    seed = seed or str(random.randrange(10**9))
    print(f"Seed {seed}", flush=True)
    moments = random.Random(seed)

    def adb(*args):
        try:
            return subprocess.check_output([adb_tool, *args], text=True, stderr=subprocess.PIPE, timeout=60)
        except (subprocess.SubprocessError, OSError, UnicodeError):
            # The command line contains the private run ticket.
            raise RuntimeError("ADB operation failed") from None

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
    failure = None
    try:
        for launch in range(60):
            fresh = before is None
            adb("shell", "am", "start", "-W", "-n", application + "/studio.app.StudioActivity",
                "-a", "studio.app.action.KILL_TEST", "--es", "run", token, "--ei", "round", str(launch),
                "--ez", "fresh", str(fresh).lower())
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
                    break
            wait_for(lambda frames: any(f.event == "BEFORE" and f.inputs > 0 for f in frames))
            time.sleep(moments.uniform(0.05, 3.0))
            # /proc/uptime and Android's elapsedRealtime both include deep sleep.
            uptime = adb("shell", "cat /proc/uptime && am force-stop " + application)
            killed_ms = uptime_ms(uptime)
            before = read()  # Only now is the last visible frame known.
            if not before or (before[0].event != "ENDED" and before[0].event != ("BEFORE" if fresh else "AFTER")):
                raise RuntimeError("Missing initial checkpoint after force-stop")
            if before[-1].event == "ENDED":
                before = None
        else:
            raise RuntimeError("Too few live intervals")
    except RuntimeError as exc:
        failure = f"Round {passes + 1} FAIL {exc}"
    except ValueError:
        failure = f"Round {passes + 1} FAIL Invalid device response"
    finally:
        try:
            adb("shell", "am", "force-stop", application)
        except RuntimeError:
            failure = (failure + " / " if failure else "") + "Cleanup FAIL"
    if failure:
        sys.exit(failure)
    print("20/20 durable checkpoints matched")


if __name__ == "__main__":
    play(*sys.argv[1:])

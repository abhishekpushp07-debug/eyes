#!/usr/bin/env python3
"""A whole season on one phone: a robot plays, one line is written for each episode.

tools/device/season-run.sh floor p75            in one sitting, or on from where the last call stopped
tools/device/season-run.sh floor p75 --live     one episode, then call it again on another day
tools/device/season-run.sh floor p75 --new      from a clean install once more, after a run that has failed

The lines lie in build/reports/device/season-<tier>-<sitting|live>.jsonl: build, engine, tier, episode, seconds, ending, and no word of the story. Those
of another build or another engine do not count. season-run.sh asks season_reports.py for the engine and hands it in. Exit code 0 when every episode is
played and one ending is named, 1 when the app has crashed or stood still, 2 when something is still to come, a pulled cable too.
"""
import argparse
import hashlib
import json
import re
import sys
import time
import zipfile
from contextlib import nullcontext
from pathlib import Path
from typing import Callable, NamedTuple

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "book3"))
from phone_ready import adb_command, find_adb
from season_reports import FAILED, PASSED, WAITING

REPORTS = Path(__file__).resolve().parents[2] / "build/reports/device"
TIERS = ("floor", "middle", "reference")
# An installation of its own, so that a clean start never takes a save from a player.
PACKAGE = "studio.app.seasonrun"
SIGNS = 12
# The robot answers at once and waits five seconds at most for the app. Half an hour without an end is no slow phone.
LONGEST, PAUSE = 1800, 2
# To install a whole season with its films takes a weak phone longer than any other command.
INSTALLING = 600
CRASH = re.compile(r"FATAL EXCEPTION|Fatal signal|Abort message|ANR in ")
ROBOT = re.compile(r"^world hash [0-9a-f]{64} revealed seq \d+ ([A-Z_]+)\s*$", re.M)
# The app has to write this line before the one of its robot: `episode 2 ended`, and `episode 2 ended, home` once an ending is reached.
EPISODE = re.compile(r"^episode (\d+) ended(?:, ([a-z0-9-]+))?\s*$", re.M)


class Run(NamedTuple):
    adb: Callable
    title: str
    build: str
    engine: str
    tier: str
    """How many episodes the title has."""
    count: int
    """Where its lines lie."""
    file: Path


def made_of(run):
    """What the app is made of. Every line says it, so that a season is never put together from two apps."""
    return {"build": run.build[:SIGNS], "engine": run.engine[:SIGNS]}


def read(log, episode):
    """What the phone's log says of this launch: (None, None) while the robot plays, or "crash", "stopped", "ended" with the ending."""
    if CRASH.search(log):
        return "crash", None
    robot = ROBOT.findall(log)
    if not robot:
        return None, None
    if robot != ["EPISODE_ENDED"]:
        return "stopped", None
    said = EPISODE.findall(log)
    numbers = [int(number) for number, _ in said]
    if numbers != [episode]:
        # A robot plays on without its cable, and then the app is further than these lines.
        raise RuntimeError(f"Episode {episode} should have ended, and the app names {numbers or 'none'}. Begin again with --new.")
    return "ended", said[0][1] or None


def process(adb):
    """The number of the running app, or nothing. The command itself succeeds without an app, so only a lost phone is an error."""
    return adb("shell", f"pidof -s {PACKAGE} || true")


def launch(adb, *extras):
    return adb("shell", "am", "start", "-S", "-W", "-n", f"{PACKAGE}/studio.app.StudioActivity", *extras)


def one(run, episode, clock=time.monotonic, wait=time.sleep):
    """The robot plays one episode. The solo app goes on to the next one by itself at each start."""
    since = run.adb("shell", "date", "+%s.%N")
    launch(run.adb, "--ez", "studio.debug.play", "true", "--es", "studio.debug.policy", "RANDOM", "--el", "studio.debug.seed", str(episode))
    pid, end = process(run.adb), clock() + LONGEST
    while pid:
        # The process is asked first: whatever it wrote before it was gone is then in the log.
        gone = process(run.adb) != pid
        word, ending = read(run.adb("logcat", "-d", f"--pid={pid}", "-T", since, "-v", "raw"), episode)
        if word or gone:
            return word or "crash", ending
        if clock() >= end:
            return "stopped", None
        wait(PAUSE)
    return "crash", None


def judge(lines, count):
    """(word, reason) for the lines of one run."""
    if lines and "failed" in lines[-1]:
        return FAILED, f"episode {lines[-1]['episode']}: {lines[-1]['failed']}"
    if len(lines) < count:
        return WAITING, f"episode {len(lines) + 1} of {count} comes next"
    endings = {line["ending"] for line in lines} - {None}
    if not endings:
        return WAITING, "the app has named no ending"
    return (PASSED, f"{count} episodes, {endings.pop()}") if len(endings) == 1 else (FAILED, "more than one ending")


def play(run, lines, write, live=False, around=lambda run, episode: nullcontext(), step=one):
    """Goes on behind the last of [lines]. A lost phone is an error and leaves no line, so the same episode comes again."""
    while judge(lines, run.count)[0] == WAITING and len(lines) < run.count:
        episode = len(lines) + 1
        with around(run, episode):
            start = time.monotonic()
            word, ending = step(run, episode)
            seconds = round(time.monotonic() - start)
        told = {"seconds": seconds, "ending": ending} if word == "ended" else {"failed": word}
        lines.append({**made_of(run), "tier": run.tier, "episode": episode, **told})
        write(lines[-1])
        if live:
            break


def packed(folder):
    """(apk, title, hash of its index, number of episodes) of the app in [folder]. What is on the phone counts, not what is compiled now."""
    metadata = json.loads((folder / "output-metadata.json").read_text(encoding="utf-8"))
    if metadata["applicationId"] != PACKAGE:
        raise RuntimeError(f"This app is not {PACKAGE}. Build it with season-run.sh.")
    apk = folder / metadata["elements"][0]["outputFile"]
    with zipfile.ZipFile(apk) as archive:
        indexes = [name for name in archive.namelist() if re.fullmatch(r"assets/titles/[^/]+/index\.json", name)]
        if len(indexes) != 1:
            raise RuntimeError("The app must hold one title and no other.")
        index = archive.read(indexes[0])
    title = json.loads(index)
    count = sum(re.fullmatch(r"s\d+/e\d+\.pack", file["path"]) is not None for file in title["files"])
    return apk, title["title"], hashlib.sha256(index).hexdigest(), count


def install(adb, apk, fresh):
    """A clean installation for a new run. An old one goes on only with the very same app."""
    if fresh:
        if f"package:{PACKAGE}" in adb("shell", "pm", "list", "packages", PACKAGE).split():
            adb("uninstall", PACKAGE)
        adb("install", str(apk))
    path = adb("shell", "pm", "path", PACKAGE).removeprefix("package:")
    if adb("shell", "sha256sum", path).split()[:1] != [hashlib.sha256(apk.read_bytes()).hexdigest()]:
        raise RuntimeError("Another app is on the phone than the one of this run. Begin again with --new.")


def load(file, run):
    """The lines of this app. Those of an older one are of no use to anybody, and a file with a hole or a line too many proves nothing."""
    try:
        lines = [dict(json.loads(line)) for line in file.read_text().splitlines()] if file.is_file() else []
    except (ValueError, TypeError):
        lines = [{}]
    if [line.get("episode") for line in lines] != list(range(1, len(lines) + 1)):
        raise RuntimeError(f"{file.name} is damaged. Begin again with --new.")
    return lines if all(made_of(run).items() <= line.items() for line in lines) else []


def walk(argv, around=lambda run, episode: nullcontext(), adb=None):
    """Plays what is still open of the run that [argv] names. Gives (run, all its lines)."""
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("tier", choices=TIERS)
    parser.add_argument("folder", type=Path, help="where the app was built")
    parser.add_argument("engine", help="what season_reports.py --engine has said")
    parser.add_argument("--live", action="store_true")
    parser.add_argument("--new", action="store_true")
    args = parser.parse_args(argv)
    apk, title, build, count = packed(args.folder)
    file = REPORTS / f"season-{args.tier}-{'live' if args.live else 'sitting'}.jsonl"
    run = Run(adb, title, build, args.engine, args.tier, count, file)
    lines = [] if args.new else load(file, run)
    if judge(lines, count)[0] != WAITING or len(lines) == count:
        return run, lines
    run = run._replace(adb=adb or adb_command(find_adb(), INSTALLING))
    if run.adb("shell", "getprop", "ro.kernel.qemu") == "1":
        raise RuntimeError("An emulator says nothing about a phone.")
    install(run.adb, apk, fresh=not lines)
    run.file.parent.mkdir(parents=True, exist_ok=True)
    if not lines:
        run.file.write_text("")
    play(run, lines, lambda line: add(run.file, line), args.live, around)
    return run, lines


def add(file, line):
    with file.open("a") as out:
        out.write(json.dumps(line) + "\n")


def main(argv, adb=None):
    run, lines = walk(argv, adb=adb)
    word, reason = judge(lines, run.count)
    print(f"{word:8}{run.title} on {run.tier}: {reason}")
    return {PASSED: 0, FAILED: 1, WAITING: 2}[word]


if __name__ == "__main__":
    try:
        sys.exit(main(sys.argv[1:]))
    except RuntimeError as error:
        print(f"STOP  {error}")
        sys.exit(2)

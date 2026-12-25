"""A test phone that is played from afar: reads do.txt on the branch phone/orders, answers with pictures on phone/out.
It knows only the words in WORDS. The app itself never leaves this machine."""
import os
import subprocess
import sys
import time
from pathlib import Path

APP = sys.argv[1]
MINUTES, IDLE = 110, 20
REMOTE = "https://x-access-token:{GITHUB_TOKEN}@github.com/{GITHUB_REPOSITORY}.git".format(**os.environ)
OUT, IN = Path("/tmp/out"), Path("/tmp/in")
KEYS = {"back": "4", "home": "3", "recents": "187", "enter": "66", "sleep": "223", "wake": "224"}
state = {"shots": 0, "film": None}


def run(*args, timeout=90):
    return subprocess.run(args, capture_output=True, timeout=timeout)


def adb(*args):
    return run("adb", *args)


def shell(*args):
    return adb("shell", *args).stdout.decode(errors="replace")


def note(text):
    with (OUT / "log.txt").open("a", encoding="utf-8") as log:
        log.write(text.rstrip() + "\n")


def shot():
    state["shots"] += 1
    (OUT / f"{state['shots']:03}.png").write_bytes(adb("exec-out", "screencap", "-p").stdout)


def film(seconds):
    command = ["adb", "shell", "screenrecord", "--time-limit", seconds, "--bit-rate", "3000000", "/sdcard/film.mp4"]
    state["film"] = subprocess.Popen(command)


def cut():
    state["film"].wait(timeout=200)
    adb("pull", "/sdcard/film.mp4", str(OUT / "film.mp4"))


def launch():
    activity = shell("cmd", "package", "resolve-activity", "--brief", APP).split()[-1]
    note(shell("am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", activity))


def log():
    note(shell("logcat", "-d", "-b", "crash"))
    note("\n".join(line for line in shell("logcat", "-d", "-t", "3000", "*:W").splitlines() if "studio" in line.lower())[-6000:])


def turn(position):
    shell("settings", "put", "system", "accelerometer_rotation", "0")
    shell("settings", "put", "system", "user_rotation", position)


WORDS = {
    "tap": lambda x, y: shell("input", "tap", x, y),
    "long": lambda x, y, ms="700": shell("input", "swipe", x, y, x, y, ms),
    "swipe": lambda x1, y1, x2, y2, ms="250": shell("input", "swipe", x1, y1, x2, y2, ms),
    "key": lambda name: shell("input", "keyevent", KEYS[name]),
    "text": lambda *words: shell("input", "text", "%s".join(words)),
    "wait": lambda seconds: time.sleep(float(seconds)),
    "shot": shot,
    "film": film,
    "cut": cut,
    "launch": launch,
    "stop": lambda: shell("am", "force-stop", APP),
    "forget": lambda: shell("pm", "clear", APP),
    "font": lambda scale: shell("settings", "put", "system", "font_scale", scale),
    "night": lambda yes: shell("cmd", "uimode", "night", yes),
    "turn": turn,
    "size": lambda size, density: (shell("wm", "size", size), shell("wm", "density", density)),
    "log": log,
    "memory": lambda: note("\n".join(shell("dumpsys", "meminfo", APP).splitlines()[:45])),
    "frames": lambda: note("\n".join(shell("dumpsys", "gfxinfo", APP).splitlines()[:40])),
}


def git(folder, *args):
    return run("git", "-C", str(folder), *args)


def answer(number):
    (OUT / "number").write_text(number)
    git(OUT, "add", "-A")
    git(OUT, "commit", "-q", "--amend", "--allow-empty", "-m", f"phone {number}")
    sent = git(OUT, "push", "-q", "-f", REMOTE, "HEAD:refs/heads/phone/out").returncode
    print("answered", number, "sent" if sent == 0 else "NOT sent", flush=True)
    for old in filter(Path.is_file, OUT.iterdir()):
        old.unlink()


for folder in (OUT, IN):
    folder.mkdir()
    git(folder, "init", "-q")
    git(folder, "config", "user.name", "test phone")
    git(folder, "config", "user.email", "phone@users.noreply.github.com")
git(OUT, "commit", "-q", "--allow-empty", "-m", "phone")
shot()
answer("ready")

seen = git(IN, "ls-remote", REMOTE, "refs/heads/phone/orders").stdout[:40]
begun = heard = time.time()
while time.time() - begun < MINUTES * 60 and time.time() - heard < IDLE * 60:
    time.sleep(2)
    head = git(IN, "ls-remote", REMOTE, "refs/heads/phone/orders").stdout[:40]
    if not head or head == seen:
        continue
    seen, heard = head, time.time()
    git(IN, "fetch", "-q", "--depth", "1", REMOTE, "phone/orders")
    number, *lines = git(IN, "show", "FETCH_HEAD:do.txt").stdout.decode().split("\n")
    for line in filter(None, (part.strip() for part in lines)):
        if line == "end":
            answer(number)
            sys.exit()
        word, *rest = line.split()
        try:
            WORDS[word](*rest)
        except Exception as fault:
            note(f"{line}: {type(fault).__name__} {fault}"[:300])
    answer(number)

"""What the phone says here is written by hand after the lines of the app and of logcat. The first phone brings real ones (P75.11, [DEV])."""
import hashlib
import io
import json
import os
import shutil
import subprocess
import tempfile
import unittest
import zipfile
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import season_run as season
from season_reports import FAILED, PASSED, WAITING

READY = "--------- beginning of main\ntitle ready\n"


WORLD = "0a" * 32


def robot(status="EPISODE_ENDED", world=WORLD):
    return f"world hash {world} revealed seq 41 {status}\n"


def ended(episode, ending="", world=WORLD):
    return READY + f"episode {episode} ended{ending and ', ' + ending}\n" + robot(world=world)


CRASHED = READY + "FATAL EXCEPTION: main\nProcess: studio.app.seasonrun, PID: 481\njava.lang.IllegalStateException\n"
WHOLE = [ended(1), ended(2, "home"), ended(3, "home")]


class Phone:
    """Has the next of [logs] at each launch. An error in place of a log is a cable that was pulled out."""

    def __init__(self, *logs):
        self.logs, self.log, self.calls, self.app, self.pid = iter(logs), "", [], None, "481"

    def __call__(self, *args):
        self.calls.append(args)
        text = " ".join(args)
        if args[0] == "logcat" and isinstance(self.log, Exception):
            raise self.log
        if "studio.debug.play" in text:
            self.log = next(self.logs)
        elif args[0] in ("install", "uninstall"):
            self.app = hashlib.sha256(Path(args[1]).read_bytes()).hexdigest() if args[0] == "install" else None
        answers = {"logcat": self.log, "pidof": self.pid, "pm list": self.app and "package:" + season.PACKAGE, "pm path": "package:/base.apk",
                   "sha256sum": f"{self.app}  /base.apk", "date": "1.000000001"}
        return next((answer or "" for key, answer in answers.items() if key in text), "")

    def installed(self):
        return [call[0] for call in self.calls if call[0] in ("install", "uninstall")]


class Living(Phone):
    """An app with a save. Its world is made of its answers, nine in each episode. Killed after an answer it has not saved that one yet, and gives it again.
    With [twice] it has saved it, and gives it again all the same."""

    def __init__(self, twice=False):
        super().__init__()
        self.twice, self.episode, self.saved = twice, 1, []

    def __call__(self, *args):
        if "studio.debug.play" in args:
            self.logs, self.dead = iter([self.play(int(args[-1]) if args[-2] == "studio.debug.stop" else None)]), False
        elif "pidof" in args[-1]:
            # It is asked twice: once behind the launch, and once before its log is read.
            self.pid, self.dead = "" if self.dead else "481", "killed" in self.log
        return super().__call__(*args)

    def play(self, stop):
        answers = list(self.saved)
        while len(answers) < ANSWERS:
            answers.append(f"answer {len(answers)}")
            if stop and stop <= len(answers) < ANSWERS:
                self.saved = answers if self.twice else answers[:-1]
                if self.twice:
                    self.saved[-1:] *= 2
                return READY + f"killed after answer {len(answers)}\n"
        self.saved, self.episode = [], self.episode + 1
        return ended(self.episode - 1, "home" if self.episode == 4 else "", world_of(answers))


ANSWERS = 9


def world_of(answers):
    return hashlib.sha256("\n".join(answers).encode()).hexdigest()


def computed(reports, build, engine, *worlds):
    """What :sim:robotSeason writes: (hash, ending) of each episode."""
    reports.mkdir(parents=True, exist_ok=True)
    lines = [{"build": build[:12], "engine": engine[:12], "episode": number, "ending": ending, "hash": world, "answers": ANSWERS}
             for number, (world, ending) in enumerate(worlds or [(WORLD, None), (WORLD, "home"), (WORLD, "home")], 1)]
    (reports / "season-p75-computer.jsonl").write_text("".join(json.dumps(line) + "\n" for line in lines))


def build(folder, version=1, package=season.PACKAGE):
    """An app with three episodes in [folder]. Gives the hash of its title."""
    packs = [{"path": f"s1/e0{number}.pack"} for number in (1, 2, 3)]
    index = json.dumps({"title": "p75", "version": version, "files": [{"path": "title.pack"}, *packs]})
    with zipfile.ZipFile(folder / "app.apk", "w") as apk:
        apk.writestr("assets/titles/p75/index.json", index)
    (folder / "output-metadata.json").write_text(json.dumps({"applicationId": package, "elements": [{"outputFile": "app.apk"}]}))
    return hashlib.sha256(index.encode()).hexdigest()


ENGINE = "e" * 40


class SeasonRunTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        reports = patch.object(season, "REPORTS", self.folder / "reports")
        reports.start()
        self.addCleanup(reports.stop)
        self.hash = build(self.folder)
        self.computed()

    def computed(self, *worlds, engine=ENGINE):
        computed(self.folder / "reports", self.hash, engine, *worlds)

    def run_season(self, phone, *flags, engine=ENGINE):
        with redirect_stdout(io.StringIO()) as out, patch.object(season.time, "sleep"):
            code = season.main(["floor", str(self.folder), engine, *flags], adb=phone)
        return code, out.getvalue().strip()

    def lines(self, mode="sitting"):
        return [json.loads(line) for line in (self.folder / f"reports/season-floor-{mode}.jsonl").read_text().splitlines()]

    def test_the_lines_of_an_episode_are_read(self):
        for log, seen in {ended(1): ("ended", None, WORLD), ended(1, "far-out"): ("ended", "far-out", WORLD), READY: (None, None, None), "": (None, None, None),
                          READY + "episode 1 ended\n": (None, None, None), READY + robot("PLAYING"): ("stopped", None, None), READY + robot("FAULTED"): ("stopped", None, None),
                          CRASHED: ("crash", None, None), ended(1) + CRASHED: ("crash", None, None), "Fatal signal 11 (SIGSEGV)": ("crash", None, None),
                          "Abort message: 'x'": ("crash", None, None), "ANR in " + season.PACKAGE: ("crash", None, None), "old " + robot(): (None, None, None),
                          robot().replace("0a", "a", 1): (None, None, None), ended(1) + robot(): ("stopped", None, None)}.items():
            self.assertEqual(seen, season.read(log, 1), log)
        for log in (READY + robot(), ended(2), ended(1) + "episode 1 ended\n", ended(1).replace("ended", "ended later"), "no " + ended(1)[len(READY):]):
            with self.assertRaisesRegex(RuntimeError, "should have ended"):
                season.read(log, 1)

    def test_the_phone_is_asked_in_these_words(self):
        """The first real phone has to understand them. A changed word shows here and not on the evening of the season."""
        phone = Phone(ended(2, "home"))
        self.assertEqual(("ended", "home", WORLD, []), season.one(season.Run(phone, "p75", "0" * 64, ENGINE, "floor", 3, None), 2))
        self.assertEqual([
            "shell date +%s.%N",
            "shell am start -S -W -n studio.app.seasonrun/studio.app.StudioActivity --ez studio.debug.play true --es studio.debug.policy RANDOM "
            "--el studio.debug.seed 2",
            "shell pidof -s studio.app.seasonrun || true", "shell pidof -s studio.app.seasonrun || true",
            "logcat -d --pid=481 -T 1.000000001 -v raw"], [" ".join(call) for call in phone.calls])

    def test_a_plain_season_is_asked_for_with_the_switch_of_the_app_and_has_lines_of_its_own(self):
        """PlainMode.kt reads this very word, at every launch: also behind a kill the phone is a weak one."""
        switch = "--ez studio.debug.plain true"
        source = Path(season.__file__).resolve().parents[2] / "app/src/debug/kotlin/studio/app/debug/PlainMode.kt"
        self.assertIn(f'SWITCH = "{switch.split()[1]}"', source.read_text())
        self.living()
        phone = Living()
        self.assertEqual(0, self.run_season(phone, "--plain", "--kill")[0])
        starts = [" ".join(call) for call in phone.calls if "start" in call]
        self.assertGreater(len(starts), 3)
        self.assertEqual([], [start for start in starts if switch not in start])
        self.assertEqual(3, len(self.lines("sitting-plain-killed")))
        self.assertFalse((self.folder / "reports/season-floor-sitting-killed.jsonl").exists())

    def test_the_command_hands_everything_on(self):
        """season-run.sh in a tree of its own, with a build and a Python that only say how they were called."""
        root = self.folder / "tree"
        (root / "tools/device").mkdir(parents=True)
        script = shutil.copy(Path(season.__file__).with_name("season-run.sh"), root / "tools/device")
        for name in ("gradlew", "python3"):
            (root / name).write_text(f'#!/bin/sh\n[ "$2" = --engine ] && echo e1 || echo {name} "$@"\n')
            (root / name).chmod(0o755)
        said = lambda *words: subprocess.run(["bash", script, *words], capture_output=True, text=True, env={**os.environ, "PATH": f"{root}:{os.environ['PATH']}"})
        self.assertEqual(["gradlew :sim:robotSeason -Pstudio.title=p75", "gradlew :app:assembleDebug -Pstudio.applicationId=studio.app.seasonrun -Pstudio.solo=p75",
                          "python3 tools/device/season_health.py floor app/build/outputs/apk/debug e1 --live --kill --new"],
                         said("floor", "p75", "--live", "--kill", "--new").stdout.splitlines())
        for words in ((), ("floor",), ("weak", "p75"), ("floor", "../p75")):
            wrong = said(*words)
            self.assertEqual((2, "", True), (wrong.returncode, wrong.stdout, wrong.stderr.startswith("tools/device/season-run.sh floor|middle")), words)

    def test_a_large_app_gets_its_time(self):
        with patch.object(season, "find_adb", return_value="adb"), patch.object(season, "adb_command", return_value=Phone(*WHOLE)) as made:
            self.assertEqual(0, self.run_season(None)[0])
        made.assert_called_once_with("adb", season.INSTALLING)

    def test_a_season_in_one_sitting_gives_one_line_for_each_episode(self):
        phone = Phone(*WHOLE)
        self.assertEqual((0, "passed  p75 on floor: 3 episodes, home"), self.run_season(phone))
        self.assertEqual([(self.hash[:12], "floor", 1, None), (self.hash[:12], "floor", 2, "home"), (self.hash[:12], "floor", 3, "home")],
                         [(line["build"], line["tier"], line["episode"], line["ending"]) for line in self.lines()])
        self.assertEqual({"build", "engine", "tier", "episode", "seconds", "ending", "hash"}, set().union(*self.lines()))
        self.assertEqual(["install"], phone.installed())

    def test_a_crash_in_the_middle_fails_and_closes_the_run(self):
        for log, what in ((CRASHED, "crash"), (READY + robot("PLAYING"), "stopped")):
            phone = Phone(ended(1), log, ended(3, "home"))
            self.assertEqual((1, f"failed  p75 on floor: episode 2: {what}"), self.run_season(phone, "--new"))
            self.assertEqual(what, self.lines()[-1]["failed"])
            again = Phone(*WHOLE)
            self.assertEqual(1, self.run_season(again)[0])
            self.assertEqual([], again.calls, "a failed run is not gone on with")
        self.assertEqual(0, self.run_season(again, "--new")[0])

    def test_an_app_that_is_gone_or_stands_still_has_failed_without_a_word(self):
        phone, times = Phone(READY, READY), iter(range(0, 10_000, 600))
        run = season.Run(phone, "p75", "0" * 64, ENGINE, "floor", 1, None)
        self.assertEqual(("stopped", None, None, []), season.one(run, 1, (), lambda: next(times), lambda pause: None))
        pids = iter(["481", "481", "512"])
        run = season.Run(lambda *args: next(pids) if "pidof" in args[-1] else READY, "p75", "0" * 64, ENGINE, "floor", 1, None)
        self.assertEqual(("crash", None, None, []), season.one(run, 1, (), lambda: 0, lambda pause: None))
        phone.pid = ""
        self.assertEqual(("crash", None, None, []), season.one(run._replace(adb=phone), 1))

    def test_an_app_that_went_after_its_last_line_has_ended(self):
        pids = ["", "481"]
        run = season.Run(lambda *args: pids.pop() if "pidof" in args[-1] else READY if pids else ended(1), "p75", "0" * 64, ENGINE, "floor", 1, None)
        self.assertEqual(("ended", None, WORLD, []), season.one(run, 1, (), lambda: 0, lambda pause: None))

    def test_a_pulled_cable_waits_and_the_same_episode_comes_again(self):
        phone = Phone(ended(1), RuntimeError("no phone"))
        with self.assertRaisesRegex(RuntimeError, "no phone"):
            self.run_season(phone)
        self.assertEqual([1], [line["episode"] for line in self.lines()])
        self.assertEqual((WAITING, "episode 2 of 3 comes next"), season.judge(self.lines(), 3))
        back = Phone(*WHOLE[1:])
        back.app = phone.app
        self.assertEqual(0, self.run_season(back)[0])
        self.assertEqual(([1, 2, 3], []), ([line["episode"] for line in self.lines()], back.installed()))

    def test_another_world_than_on_the_computer_fails_and_closes_the_run(self):
        for log in (ended(2, "home", world="0b" * 32), ended(2, "adrift"), ended(2)):
            phone = Phone(ended(1), log, ended(3, "home"))
            self.assertEqual((1, "failed  p75 on floor: episode 2: another_world"), self.run_season(phone, "--new"))
            self.assertEqual([1, 2], [line["episode"] for line in self.lines()])
        self.computed((WORLD, None), ("0b" * 32, "home"), (WORLD, "home"))
        self.assertEqual(1, self.run_season(Phone(*WHOLE), "--new")[0])
        self.assertEqual(0, self.run_season(Phone(ended(1), ended(2, "home", world="0b" * 32), ended(3, "home")), "--new")[0])

    def test_without_the_season_of_the_computer_no_phone_is_asked(self):
        phone, file = Phone(*WHOLE), self.folder / "reports/season-p75-computer.jsonl"
        for ruin in (lambda: self.computed((WORLD, None)), lambda: computed(self.folder / "reports", "f" * 64, ENGINE), file.unlink):
            ruin()
            with self.assertRaisesRegex(RuntimeError, r"not played the season yet: ./gradlew :sim:robotSeason -Pstudio.title=p75"):
                self.run_season(phone)
        self.assertEqual([], phone.calls)

    def living(self):
        world = world_of([f"answer {number}" for number in range(ANSWERS)])
        self.computed((world, None), (world, None), (world, "home"))

    def test_an_app_that_is_killed_comes_to_the_same_world(self):
        self.living()
        phone = Living()
        self.assertEqual((0, "passed  p75 on floor: 3 episodes, home"), self.run_season(phone, "--kill"))
        cuts = [season.places(f"{self.hash}-{number}", ANSWERS) for number in (1, 2, 3)]
        self.assertEqual(cuts, [line["killed_after"] for line in self.lines("sitting-killed")])
        self.assertEqual([3, 3, 3], list(map(len, cuts)))
        self.assertEqual(12, sum("studio.debug.play" in call for call in phone.calls), "three kills and one end in each episode")
        self.assertEqual(0, self.run_season(Living())[0], "without a kill it is a run of its own")
        self.assertNotIn("killed_after", self.lines()[0])

    def test_an_answer_given_twice_after_a_kill_is_another_world(self):
        self.living()
        self.assertEqual((1, "failed  p75 on floor: episode 1: another_world"), self.run_season(Living(twice=True), "--kill"))
        self.assertEqual(3, len(self.lines("sitting-killed")[0]["killed_after"]))
        self.assertEqual(0, self.run_season(Living(twice=True))[0], "only the kill shows it")

    def test_an_app_that_does_not_die_when_it_should_proves_nothing(self):
        self.assertEqual((1, "failed  p75 on floor: episode 1: not_killed"), self.run_season(Phone(*WHOLE), "--kill"))
        self.assertEqual((1, "failed  p75 on floor: episode 1: crash"), self.run_season(Phone(CRASHED), "--kill", "--new"))

    def test_an_app_that_dies_by_itself_between_two_kills_has_crashed(self):
        """The system may take it away without a word. That is no kill of ours, and the season would go on over it."""
        pids = iter(["481", "481", ""])
        run = season.Run(lambda *args: next(pids) if "pidof" in args[-1] else READY, "p75", "0" * 64, ENGINE, "floor", 1, None)
        self.assertEqual(("crash", None, None, []), season.one(run, 1, (2,), lambda: 0, lambda pause: None))

    def test_an_app_that_is_dead_before_it_is_looked_for_was_killed_all_the_same(self):
        phone = Phone("killed after answer 2\n", "killed after answer 4\n", ended(1))
        run = season.Run(phone, "p75", "0" * 64, ENGINE, "floor", 1, None)
        phone.pid = ""
        self.assertEqual(("crash", None, None, [2, 4]), season.one(run, 1, (2, 4)))

    def test_a_cable_pulled_between_two_kills_goes_on_behind_them(self):
        """The robot has gone on alone to answer 6, and is told to die after 2 once more."""
        self.living()
        phone = Living()
        phone.saved = [f"answer {number}" for number in range(6)]
        run = season.Run(phone, "p75", self.hash, ENGINE, "floor", 3, None)
        word, _, world, died = season.one(run, 1, (2, 5, 8), lambda: 0, lambda pause: None)
        self.assertEqual(("ended", world_of([f"answer {number}" for number in range(ANSWERS)]), [7, 7, 8]), (word, world, died))

    def test_an_emulator_is_no_phone(self):
        with self.assertRaisesRegex(RuntimeError, "emulator"):
            self.run_season(lambda *args: "1" if "ro.kernel.qemu" in args else "")

    def test_live_plays_one_episode_and_goes_on_another_day(self):
        phone = Phone(*WHOLE)
        self.assertEqual([2, 2, 0], [self.run_season(phone, "--live")[0] for _ in range(3)])
        self.assertEqual(([1, 2, 3], ["install"]), ([line["episode"] for line in self.lines("live")], phone.installed()))

    def test_a_season_without_its_ending_does_not_pass(self):
        self.computed(*[(WORLD, None)] * 3)
        self.assertEqual((2, "waiting p75 on floor: the app has named no ending"), self.run_season(Phone(ended(1), ended(2), ended(3))))
        lines = [{"episode": number, "ending": ending} for number, ending in enumerate((None, "home", "adrift"), 1)]
        self.assertEqual(FAILED, season.judge(lines, 3)[0])
        self.assertEqual(PASSED, season.judge(lines[:2], 2)[0])

    def test_a_season_played_with_an_older_engine_is_played_again(self):
        self.assertEqual(0, self.run_season(Phone(*WHOLE))[0])
        phone = Phone(*WHOLE)
        self.assertEqual((0, []), (self.run_season(phone)[0], phone.calls), "nothing is open")
        self.computed(engine="f" * 40)
        self.assertEqual(0, self.run_season(phone, engine="f" * 40)[0])
        self.assertEqual((["f" * 12] * 3, ["install"]), ([line["engine"] for line in self.lines()], phone.installed()))

    def test_a_damaged_file_stops_and_proves_nothing(self):
        self.assertEqual(0, self.run_season(Phone(*WHOLE))[0])
        file = self.folder / "reports/season-floor-sitting.jsonl"
        one, two, three = file.read_text().splitlines(keepends=True)
        for text in (one + two + two, one + three, one + two[:20], one + "7\n", one + "{}\n", one + "\n" + two):
            file.write_text(text)
            phone = Phone(*WHOLE)
            with self.assertRaisesRegex(RuntimeError, "season-floor-sitting.jsonl is damaged. Begin again with --new"):
                self.run_season(phone)
            self.assertEqual([], phone.calls, text)
        file.write_text(one.replace(ENGINE[:12], "f" * 12) + two)
        self.assertEqual((0, ["install"]), (self.run_season(phone)[0], phone.installed()), "half of an older app is an older app")
        file.write_text("".join(json.dumps({key: value for key, value in line.items() if key != "hash"}) + "\n" for line in map(json.loads, (one, two, three))))
        self.assertEqual((0, ["install"]), (self.run_season(phone := Phone(*WHOLE))[0], phone.installed()), "an evening whose world nobody has kept")
        file.write_text("")
        self.assertEqual(2, self.run_season(Phone(ended(1)), "--live")[0])

    def test_another_build_begins_anew_and_another_app_is_refused(self):
        phone = Phone(*WHOLE[:2], *WHOLE)
        self.assertEqual([2, 2], [self.run_season(phone, "--live")[0] for _ in range(2)])
        self.hash = build(self.folder, version=2)
        self.computed()
        self.assertEqual(2, self.run_season(phone, "--live")[0])
        self.assertEqual([1], [line["episode"] for line in self.lines("live")])
        self.assertEqual(["install", "uninstall", "install"], phone.installed())
        stranger = Phone(*WHOLE)
        stranger.app = "f" * 64
        with self.assertRaisesRegex(RuntimeError, "Another app"):
            self.run_season(stranger, "--live")
        with zipfile.ZipFile(self.folder / "app.apk", "a") as apk:
            apk.writestr("assets/titles/mini/index.json", "{}")
        with self.assertRaisesRegex(RuntimeError, "one title and no other"):
            self.run_season(phone)
        build(self.folder, package="studio.app.phonecheck")
        with self.assertRaisesRegex(RuntimeError, "not studio.app.seasonrun"):
            self.run_season(phone)


if __name__ == "__main__":
    unittest.main()

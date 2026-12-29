"""A story that moves in touches its own folder and nothing else."""
import hashlib
import subprocess
import tempfile
import unittest
from pathlib import Path

GATE = Path(__file__).resolve().with_name("story-gate.sh")
REPORT = "docs/book3/phase-55-report.md"


class StoryGate(unittest.TestCase):
    def setUp(self):
        place = tempfile.TemporaryDirectory()
        self.addCleanup(place.cleanup)
        self.root = Path(place.name)
        self.git("init", "-q", "-b", "main")
        self.write("engine/Vm.kt", "engine")
        self.write(REPORT, "# Report\n")
        for title in ("lamp", "other"):
            self.write(f"titles/{title}/title.toml", "")
            self.seal(title, "e1.txt", "one")
        self.commit()
        self.git("checkout", "-q", "-b", "story")

    def git(self, *words):
        who = ["-c", "user.name=t", "-c", "user.email=t@example.com", "-c", "commit.gpgsign=false"]
        subprocess.run(["git", *who, *words], cwd=self.root, check=True, capture_output=True)

    def commit(self):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "x")

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text)

    def seal(self, title, chapter, text):
        season = f"titles/{title}/seasons/s1"
        self.write(f"{season}/{chapter}", text)
        with (self.root / season / "SHA256SUMS").open("a") as sums:
            sums.write(f"{hashlib.sha256(text.encode()).hexdigest()}  {chapter}\n")

    def gate(self, title="lamp"):
        run = subprocess.run(["bash", str(GATE), title, "main"], cwd=self.root, capture_output=True, text=True)
        return run.returncode, [line for line in run.stdout.splitlines() if line.startswith("RED")], run.stdout

    def red(self, *paths):
        code, lines, _ = self.gate()
        self.assertEqual(1, code)
        self.assertEqual(list(paths), [line.split()[1] for line in lines])

    def test_a_new_chapter_in_its_own_folder_passes(self):
        self.seal("lamp", "e2.txt", "two")
        self.write("titles/lamp/assets/image/a b.png", "x")
        self.assertEqual(0, self.gate()[0])
        self.commit()
        code, _, text = self.gate()
        self.assertEqual(0, code)
        self.assertIn("green", text)

    def test_the_engine_another_title_and_a_file_git_does_not_know_are_named(self):
        self.write("engine/Vm.kt", "engine, a little different")
        self.seal("other", "e2.txt", "two")
        self.commit()
        self.write("ui/New name.kt", "new")
        code, lines, _ = self.gate()
        self.assertEqual(1, code)
        self.assertEqual(4, len(lines))
        for path in ("engine/Vm.kt", "titles/other/seasons/s1/e2.txt", "titles/other/seasons/s1/SHA256SUMS", "ui/New name.kt"):
            self.assertTrue(any(path in line for line in lines), path)

    def test_a_file_that_moves_into_the_title_is_missed_where_it_was(self):
        self.git("mv", "engine/Vm.kt", "titles/lamp/Vm.kt")
        self.commit()
        self.red("engine/Vm.kt")

    def test_a_touched_a_lost_and_an_unsealed_chapter_are_named(self):
        self.write("titles/lamp/seasons/s1/e1.txt", "one!")
        self.red("titles/lamp/seasons/s1/e1.txt")
        (self.root / "titles/lamp/seasons/s1/e1.txt").unlink()
        self.red("titles/lamp/seasons/s1/e1.txt")
        self.write("titles/lamp/seasons/s1/e1.txt", "one")
        self.write("titles/lamp/seasons/s1/e10.txt", "ten")
        self.red("titles/lamp/seasons/s1/e10.txt")

    def test_a_seal_that_comes_off_is_named_and_a_new_version_is_only_told(self):
        sums = "titles/lamp/seasons/s1/SHA256SUMS"
        self.write("titles/lamp/seasons/s1/e1.txt", "one, once more")
        self.write(sums, f"{hashlib.sha256(b'one, once more').hexdigest()}  e1.txt")
        code, _, text = self.gate()
        self.assertEqual(0, code)
        self.assertIn("new    titles/lamp/seasons/s1/e1.txt", text)
        (self.root / sums).unlink()
        self.red("titles/lamp/seasons/s1/e1.txt")

    def test_a_reason_lets_one_path_through_and_no_other(self):
        self.write("engine/Vm.kt", "2")
        self.write("engine/Vm.kt.bak", "2")
        self.write(REPORT, "- `engine/Vm.kt`: a new prompt of the last chapter\n- `engine/Vm.kt.bak`:  \n")
        self.red("engine/Vm.kt.bak")

    def test_a_title_that_is_not_there_and_a_base_that_is_not_there_are_no_green(self):
        self.assertEqual(2, self.gate("lantern")[0])
        self.assertEqual(2, self.gate("../lamp")[0])
        run = subprocess.run(["bash", str(GATE), "lamp", "nowhere"], cwd=self.root, capture_output=True)
        self.assertEqual(2, run.returncode)


if __name__ == "__main__":
    unittest.main()

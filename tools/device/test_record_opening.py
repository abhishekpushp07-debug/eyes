import os
from pathlib import Path
import subprocess
import tempfile
import unittest


SCRIPT = Path(__file__).with_name("record-opening.sh")
FAKE_ADB = r"""#!/usr/bin/env bash
set -eu
case "$*" in
    get-state) [[ $CASE != offline ]] ;;
    'shell mktemp /data/local/tmp/studio-opening-XXXXXXXX')
        if [[ $CASE == invalid ]]; then echo /data/local/tmp/other
        else printf '/data/local/tmp/studio-opening-A1b2C3d4\r\n'; fi ;;
    'shell screenrecord --time-limit 30 /data/local/tmp/studio-opening-A1b2C3d4')
        [[ $CASE != interrupted ]] || exit 130 ;;
    'pull /data/local/tmp/studio-opening-A1b2C3d4 '*)
        [[ $CASE != empty ]] || exit 0
        printf sample > "$3"
        [[ $CASE != partial ]] || exit 44 ;;
    'shell rm -f /data/local/tmp/studio-opening-A1b2C3d4') echo removed >> "$LOG" ;;
    *) echo unexpected >> "$LOG"; exit 99 ;;
esac
"""


class OpeningRecordingTest(unittest.TestCase):
    def test_keep_only_a_completed_private_recording(self):
        for case in ("success", "offline", "invalid", "interrupted", "partial", "empty"):
            with self.subTest(case=case), tempfile.TemporaryDirectory() as work:
                folder = Path(work)
                adb = folder / "adb"
                adb.write_text(FAKE_ADB)
                adb.chmod(0o700)
                log = folder / "trace"
                env = dict(os.environ, PATH=work + os.pathsep + os.environ["PATH"], CASE=case, LOG=str(log))
                output = folder / "private recordings"
                output.mkdir()
                other = output / "existing.mp4"
                other.write_bytes(b"keep")
                run = subprocess.run(["bash", SCRIPT, output], env=env, capture_output=True)
                self.assertEqual(b"keep", other.read_bytes())
                self.assertEqual(case == "success", run.returncode == 0)
                self.assertEqual(case == "success", b"Private recording saved" in run.stdout)
                clips = list(output.glob("opening-*.mp4"))
                self.assertEqual(1 if case == "success" else 0, len(clips))
                if clips:
                    self.assertEqual(b"sample", clips[0].read_bytes())
                    self.assertEqual(0, clips[0].stat().st_mode & 0o077)
                if case in ("invalid", "offline"):
                    self.assertFalse(log.exists())
                else:
                    self.assertEqual("removed\n", log.read_text())


if __name__ == "__main__":
    unittest.main()

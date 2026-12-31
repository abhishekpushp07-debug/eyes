import re
import subprocess
import tempfile
import unittest
from pathlib import Path

import shards

JARS = [str(jar) for name in ("junit-4.13*.jar", "hamcrest-core-1.3.jar")
        for jar in (Path.home() / ".gradle/caches/modules-2/files-2.1").rglob(name) if "sources" not in jar.name]
TEST = """
import org.junit.*;
public class LampTest {
    @Test public void holds() {}
    @Test public void breaks() { Assert.fail("a < b & \\"c\\""); }
    @Test public void waits() { Assume.assumeTrue(false); }
    @Ignore @Test public void rests() {}
}
"""


@unittest.skipUnless(JARS, "no JUnit in the cache of Gradle: build once")
class ShardsTest(unittest.TestCase):
    def test_a_whole_module_leaves_its_results_where_gradle_leaves_them(self):
        with tempfile.TemporaryDirectory() as folder:
            home = Path(folder)
            (home / "LampTest.java").write_text(TEST)
            subprocess.run(["javac", "-cp", ":".join(JARS), "-d", folder, f"{folder}/LampTest.java"], check=True)
            old = home / "build/test-results/testDebugUnitTest/TEST-GoneTest.xml"
            old.parent.mkdir(parents=True)
            old.write_text("<testsuite/>")
            how = {"java": "java", "args": [], "cp": [folder, *JARS], "dir": folder, "task": "testDebugUnitTest"}
            _, red = shards.run(how, ["LampTest"], f"{folder}/part", shards.results(how))
            self.assertEqual(1, len(red), red)
            found = {file.name: file.read_text() for file in old.parent.iterdir()}
            self.assertEqual(["TEST-LampTest.xml"], list(found), "what an older run left there is gone")
            text = found["TEST-LampTest.xml"]
            self.assertIn('tests="4" skipped="2" failures="1" errors="0"', text)
            ends = dict(re.findall(r'<testcase name="(\w+)" classname="LampTest">(.*)</testcase>', text))
            self.assertEqual({"holds": "", "breaks": "<failure/>", "waits": "<skipped/>", "rests": "<skipped/>"}, ends)


if __name__ == "__main__":
    unittest.main()

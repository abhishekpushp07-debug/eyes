"""A walk that stopped, was never run or found something is never green."""
import tempfile
import unittest
from pathlib import Path

from walk_report import report

HEAD = '<testsuite><testcase name="as ordered[season, Best]" time="8.2">'


class WalkReportTest(unittest.TestCase):
    def said(self, body, robot=0):
        with tempfile.TemporaryDirectory() as folder:
            if body:
                Path(folder, "TEST-studio.app.walk.OrderedWalkTest.xml").write_text(body, encoding="utf-8")
            lines, left = report("mini", "best", robot, folder, "")
            return "\n".join(lines), left

    def test_a_green_walk_is_closed(self):
        text, left = self.said(HEAD + "</testcase></testsuite>")
        self.assertEqual(0, left)
        self.assertIn("ends as the engine does · season, Best", text)

    def test_a_lost_walk_says_where(self):
        why = "studio.app.walk.Parting: Episode 1, Best, answer 2 of 8 (Send): nobody opens the door\n\tat studio.app"
        text, left = self.said(f"{HEAD}<failure>{why}</failure></testcase></testsuite>")
        self.assertEqual(1, left)
        self.assertIn("  Episode 1, Best, answer 2 of 8 (Send): nobody opens the door", text)

    def test_a_finding_keeps_it_open(self):
        text, left = self.said(HEAD + "</testcase><system-out>finding=e1-2: too small\nfinding=e1-2: too small</system-out></testsuite>")
        self.assertEqual(1, left)
        self.assertEqual(1, text.count("found · e1-2: too small"))

    def test_nothing_walked_and_a_red_robot_are_open(self):
        self.assertEqual(2, self.said("", robot=1)[1])
        self.assertEqual(1, self.said(HEAD + "<skipped/></testcase></testsuite>")[1])


if __name__ == "__main__":
    unittest.main()

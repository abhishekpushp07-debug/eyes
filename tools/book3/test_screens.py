import copy
import io
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

import screens

BUDGETS = "| Budget | Floor device |\n| Chat | 180 MB | 220 MB |\n| Room | 260 MB | 320 MB |\n"
KINDS = 'mapOf(\n            "film" to Kind(counted = true),\n            "leak" to Kind(roaming = true),\n        )'
FILM = {"id": "film", "phase": 54, "crew": "S04", "memory_mb": 220, "decoders": 1, "frame_ms": 16.6, "battery": 2.5, "why": "One decoder."}
WIRING = {"58": "import studio.surfaces.leak.leakSurface\n", "63": "import studio.apps.chat.media.Muted\nimport studio.apps.social.feed.socialApp\n",
          "72": "import studio.apps.casefile.CaseFilePlugin\n"}
CREWS = "| Crew | Phases |\n| S06 | 58, then 66's machinery | 63 |\n| S09 | 63, then the forms |\n"
GOOD = {"plain": ["leak", "social", "casefile"], "plain_memory": "Chat", "ceiling": "Room", "screen": [FILM]}


class ScreensTest(unittest.TestCase):
    def one(self, change, budgets=BUDGETS, kinds=KINDS):
        data = copy.deepcopy(GOOD)
        change(data)
        return screens.faults(data, budgets, kinds, WIRING, CREWS)

    def test_a_tool_or_an_app_without_a_line_is_named_with_its_crew(self):
        self.assertEqual([], self.one(lambda data: None))
        rest = "has no line and is not in 'plain'"
        named = [f"leak: {rest}. S06 says what it may take", f"social: {rest}. S09 says what it may take", f"casefile: {rest}. Its crew says what it may take"]
        self.assertEqual(named, self.one(lambda data: data["plain"].clear()))
        self.assertEqual([f"film: {rest}. Its crew says what it may take"], self.one(lambda data: data["screen"].clear()))

    def test_a_table_of_tools_that_cannot_be_read_is_no_empty_one(self):
        self.assertEqual([f"{screens.KINDS}: holds no tool in a form that is read here"], self.one(lambda data: None, kinds="mapOf()"))

    def test_a_limit_stays_between_the_chat_and_the_room(self):
        self.assertIn("261 MB is over", self.one(lambda data: data["screen"][0].update(memory_mb=261))[0])
        self.assertEqual([], self.one(lambda data: data["screen"][0].update(memory_mb=260)))
        self.assertIn("179 MB is less", self.one(lambda data: data["screen"][0].update(memory_mb=179))[0])

    def test_a_row_that_budgets_no_longer_has_is_an_error_and_not_a_zero(self):
        self.assertIn("ceiling: ", self.one(lambda data: None, BUDGETS.replace("Room", "Hall"))[0])
        self.assertIn("plain_memory: ", self.one(lambda data: None, BUDGETS.replace("180 MB", "some"))[0])

    def test_a_missing_reason_a_text_for_a_number_and_a_second_line_are_named(self):
        self.assertEqual(["film: why is missing or of the wrong kind"], self.one(lambda data: data["screen"][0].pop("why")))
        self.assertIn("film: decoders", self.one(lambda data: data["screen"][0].update(decoders="one"))[0])
        for value in (float("nan"), float("inf"), -1.0):
            self.assertEqual(["film: battery is no limit"], self.one(lambda data: data["screen"][0].update(battery=value)))
        self.assertEqual(["film: has two lines"], self.one(lambda data: data["screen"].append(dict(FILM))))
        self.assertEqual(["leak: has two lines"], self.one(lambda data: data["screen"].append(dict(FILM, id="leak"))))

    def test_the_real_file_is_in_order(self):
        found = screens.load(screens.ROOT)
        self.assertEqual([], screens.faults(*found))
        self.assertIn("social", screens.brought(*found[3:])[0])

    def test_the_command_ends_with_1_when_something_is_wrong(self):
        with patch.object(screens, "load", return_value=(copy.deepcopy(GOOD), BUDGETS, KINDS, WIRING, CREWS)), redirect_stdout(io.StringIO()) as said:
            self.assertEqual([0, 0, 1], [screens.main([]), screens.main(["film"]), screens.main(["flim"])])
        self.assertIn("1 screens and 3 plain ones are in order\nid: film\nphase: 54\n", said.getvalue())
        self.assertIn(f"\n{screens.SCREENS} has no line for it\n", said.getvalue())
        wrong = {**copy.deepcopy(GOOD), "plain": ["leak", "social"]}
        with patch.object(screens, "load", return_value=(wrong, BUDGETS, KINDS, WIRING, CREWS)), redirect_stdout(io.StringIO()) as said:
            self.assertEqual(1, screens.main([]))
        self.assertEqual("casefile: has no line and is not in 'plain'. Its crew says what it may take\n", said.getvalue(), "and never that it is in order")


if __name__ == "__main__":
    unittest.main()

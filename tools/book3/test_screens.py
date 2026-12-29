import copy
import tomllib
import unittest

import screens

BUDGETS = "| Budget | Floor device |\n| Chat | 180 MB | 220 MB |\n| Room | 260 MB | 320 MB |\n"
KINDS = 'mapOf(\n            "film" to Kind(counted = true),\n            "leak" to Kind(roaming = true),\n        )'
FILM = {"id": "film", "phase": 54, "crew": "S04", "memory_mb": 220, "decoders": 1, "frame_ms": 16.6, "battery": 2.5, "why": "One decoder."}
GOOD = {"plain": ["leak"], "plain_memory": "Chat", "ceiling": "Room", "screen": [FILM]}


class ScreensTest(unittest.TestCase):
    def one(self, change, budgets=BUDGETS, kinds=KINDS):
        data = copy.deepcopy(GOOD)
        change(data)
        return screens.faults(data, budgets, kinds)

    def test_a_tool_without_a_line_is_named(self):
        self.assertEqual([], self.one(lambda data: None))
        self.assertIn("leak: a tool without", self.one(lambda data: data["plain"].clear())[0])
        self.assertIn("film: a tool without", self.one(lambda data: data["screen"].clear())[0])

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
        self.assertEqual(["film: has two lines"], self.one(lambda data: data["screen"].append(dict(FILM))))
        self.assertEqual(["leak: has two lines"], self.one(lambda data: data["screen"].append(dict(FILM, id="leak"))))

    def test_the_real_file_is_in_order(self):
        data = tomllib.loads((screens.ROOT / screens.SCREENS).read_text())
        sources = [(screens.ROOT / name).read_text() for name in (screens.BUDGETS, screens.KINDS)]
        self.assertEqual([], screens.faults(data, *sources))
        self.assertGreater(len(screens.kinds(sources[1])), 0)


if __name__ == "__main__":
    unittest.main()

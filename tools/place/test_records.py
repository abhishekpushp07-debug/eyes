import json
import tempfile
import tomllib
import unittest
from pathlib import Path

import records

TITLE = Path(__file__).resolve().parents[2] / "titles/_fixtures/p68/assets/place"


class RecordsTest(unittest.TestCase):
    def written(self, *licence):
        with tempfile.TemporaryDirectory() as folder:
            pictures = {"still": {"asset": "attic-a"}, "round": {"asset": "attic-a-round"}}
            (Path(folder) / "attic.json").write_text(json.dumps({"stands": [{"pictures": pictures}, {}]}))
            records.write(Path(folder), "attic", 'a "good" tool', *licence)
            return {file.name.split(".")[0]: tomllib.loads(file.read_text("utf-8")) for file in Path(folder).glob("*.asset.toml")}

    def test_every_file_says_where_it_comes_from(self):
        told = self.written("own work")
        self.assertEqual({"attic", "attic-a", "attic-a-round"}, set(told))
        self.assertEqual({"source": "composed", "tool": 'a "good" tool', "licence": "own work"}, told["attic"])
        self.assertEqual("assets/place/attic.glb", told["attic-a-round"]["part_of"])

    def test_a_licence_that_nobody_gave_is_not_made_up(self):
        self.assertTrue(all("licence" not in one for one in self.written().values()))

    def test_the_store_room_has_one_beside_each_file(self):
        files = {file.name.split(".")[0] for file in TITLE.iterdir() if file.suffix in (".glb", ".webp")}
        self.assertEqual(files, {file.name.split(".")[0] for file in TITLE.glob("*.asset.toml")})


if __name__ == "__main__":
    unittest.main()

from decimal import Decimal
from pathlib import Path
import random
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).parents[1]))
import price


class PriceTest(unittest.TestCase):
    def setUp(self):
        self.place = tempfile.TemporaryDirectory()
        self.folder = Path(self.place.name)
        self.addCleanup(self.place.cleanup)

    def put(self, name, cost="", kind="webp", size=1000):
        (self.folder / f"{name}.{kind}").write_bytes(b"x" * size)
        (self.folder / f"{name}.asset.toml").write_text('maker = "crew"\n[cost]\n' + cost, "utf-8")

    def test_two_hundred_records_add_up_to_the_last_paisa(self):
        dice, paise, minutes = random.Random(4), 0, 0
        for i in range(200):
            spent, worked = dice.randrange(1, 900_000), dice.randrange(1, 600)
            paise, minutes = paise + spent, minutes + worked
            self.put(f"a{i:03}", f'hours = {worked / 100}\ntries = 3\nseconds = 0\nmoney = "{spent // 100}.{spent % 100:02}"\ncurrency = "INR"')
        total = price.add(price.read(self.folder))
        self.assertEqual({"INR": Decimal(paise) / 100}, total["money"])
        self.assertEqual((Decimal(minutes) / 100, 400, 200_000), (total["hours"], total["thrown"], total["bytes"]))
        self.assertNotIn("at least", price.page(price.read(self.folder), {}))

    def test_what_nobody_wrote_down_is_named_and_never_zero(self):
        self.put("door", 'hours = 1\ntries = 1\nmoney = "10.00"\ncurrency = "INR"')
        self.put("lamp", 'hours = 1\ntries = 1')
        self.put("free", 'hours = 0\ntries = 1\nmoney = "0"')
        rows = price.read(self.folder)
        self.assertEqual({"hours": 0, "tries": 0, "seconds": 3, "money": 1}, price.add(rows)["unknown"])
        text = price.page(rows, {})
        self.assertIn("at least 10.00 INR", text)
        self.assertIn("MB, 2 hours by hand, at least 0 generated seconds, 0 tries", text)
        self.assertIn("Nobody wrote down money</b> for 1: lamp", text)

    def test_a_file_without_a_record_is_unknown_and_not_left_out(self):
        self.put("door", 'hours = 1\ntries = 1\nseconds = 0\nmoney = "10.00"\ncurrency = "INR"')
        (self.folder / "lost.mp4").write_bytes(b"x" * 300)
        (self.folder / "lost.strip.webp").write_bytes(b"x" * 50)
        (self.folder / "LICENSES.md").write_text("not an asset")
        rows = price.read(self.folder)
        self.assertEqual([("door", "picture", 1000), ("lost", "film", 350)], [(r["name"], r["kind"], r["bytes"]) for r in rows])
        self.assertEqual({"hours": 1, "tries": 1, "seconds": 1, "money": 1}, price.add(rows)["unknown"])
        self.assertIn("at least 10.00 INR", price.page(rows, {}))

    def test_generated_seconds_are_added(self):
        self.put("a", 'seconds = 12.5')
        self.put("b", 'seconds = 7.5')
        self.put("c")
        rows = price.read(self.folder)
        self.assertEqual((Decimal(20), 1), (price.add(rows)["seconds"], price.add(rows)["unknown"]["seconds"]))
        self.assertIn("at least 20.0 generated seconds", price.page(rows, {}))

    def test_two_currencies_stay_two(self):
        self.put("a", 'money = "10.00"\ncurrency = "INR"')
        self.put("b", 'money = "2.50"\ncurrency = "USD"', "mp4")
        self.assertIn("10.00 INR + 2.50 USD", price.page(price.read(self.folder), {}))

    def test_the_season_is_a_span_and_says_what_it_cannot_know(self):
        for i, spent in enumerate((1, 10, 11, 12, 13, 14, 15, 900)):
            self.put(f"p{i}", f'money = "{spent}.00"\ncurrency = "INR"')
        asked = price.season(price.read(self.folder), {"two": {"picture": 10, "film": 2}, "three": {"picture": 0, "film": 0}})
        self.assertEqual(({"INR": (Decimal(110), Decimal(140))}, ["film"]), asked["two"])
        self.assertEqual(({}, []), asked["three"])
        text = price.page(price.read(self.folder), {"two": {"picture": 10, "film": 2}, "four": {"film": 1}})
        self.assertIn("more than 110 to 140 INR", text)
        self.assertIn("<td>unknown</td><td>film</td>", text)

    def test_a_record_that_cannot_be_right_is_refused_by_name(self):
        for cost, word in (('money = 12.5', "as a text"), ('money = "12.505"\ncurrency = "INR"', "cannot be"),
                           ('money = "-3"\ncurrency = "INR"', "cannot be"), ('money = "ten"', "not a number"),
                           ('money = "3"', "currency"), ('hours = -1', "cannot be"), ('money = "NaN"', "cannot be")):
            self.put("lamp", cost)
            with self.assertRaisesRegex(price.Refused, "lamp.*" + word, msg=cost):
                price.read(self.folder)

    def test_a_film_counts_once_with_all_its_files(self):
        self.put("yard", 'money = "1"\ncurrency = "INR"', "large.mp4", 500)
        (self.folder / "yard.small.mp4").write_bytes(b"x" * 300)
        (self.folder / "yard-two.webp").write_bytes(b"x" * 9)
        self.assertEqual([("yard", "film", 800, Decimal(1)), ("yard-two", "picture", 9, None)],
                         [(r["name"], r["kind"], r["bytes"], r["money"]) for r in price.read(self.folder)])


if __name__ == "__main__":
    unittest.main()

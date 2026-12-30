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

    def test_a_poster_is_part_of_its_film_and_no_picture_of_its_own(self):
        clip, img = self.folder / "assets/clip/e1", self.folder / "assets/img/e1"
        clip.mkdir(parents=True)
        img.mkdir(parents=True)
        self.put("assets/clip/e1/yard", 'money = "9.00"\ncurrency = "INR"', "mp4", 500)
        (img / "yard-poster.webp").write_bytes(b"x" * 40)
        (img / "yard-poster.asset.toml").write_text('part_of = "assets/clip/e1/yard.mp4"\n')
        row, = price.read(self.folder)
        self.assertEqual(("yard", "film", 540, Decimal(9)), (row["name"], row["kind"], row["bytes"], row["money"]))
        (img / "yard-poster.asset.toml").write_text('part_of = "assets/clip/e1/gate.mp4"\n')
        with self.assertRaisesRegex(price.Refused, "gate.mp4"):
            price.read(self.folder)

    def test_a_file_without_a_record_is_unknown_and_not_left_out(self):
        self.put("door", 'hours = 1\ntries = 1\nseconds = 0\nmoney = "10.00"\ncurrency = "INR"')
        (self.folder / "lost.mp4").write_bytes(b"x" * 300)
        (self.folder / "lost.large.mp4").write_bytes(b"x" * 50)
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

    def test_one_thing_is_paid_once_whatever_the_currency(self):
        for i in range(4):
            self.put(f"r{i}", 'money = "100.00"\ncurrency = "INR"')
            self.put(f"u{i}", 'money = "2.00"\ncurrency = "USD"')
        spans, _ = price.season(price.read(self.folder), {"two": {"picture": 10}})["two"]
        self.assertEqual({"INR": (Decimal(0), Decimal(1000)), "USD": (Decimal(0), Decimal(20))}, spans)

    def test_what_was_free_is_part_of_the_span(self):
        for i in range(3):
            self.put(f"f{i}", 'money = "0"')
        self.put("paid", 'money = "800.00"\ncurrency = "INR"')
        self.put("song", 'money = "0"', "ogg")
        self.put("tune", 'money = "0"', "ogg")
        needs = {"two": {"picture": 10}, "three": {"sound": 4}}
        rows = [r for r in price.read(self.folder) if r["name"] != "f0"]
        self.assertEqual({"INR": (Decimal(0), Decimal(8000))}, price.season(rows, needs)["two"][0])
        self.assertIn("<td>three</td><td>0</td><td></td>", price.page(price.read(self.folder), needs))

    def test_one_thing_alone_is_no_span_and_a_span_is_never_rounded_shut(self):
        self.put("p", 'money = "10.40"\ncurrency = "INR"')
        needs = {"two": {"picture": 1}}
        self.assertEqual({"two": ({}, ["picture"])}, price.season(price.read(self.folder), needs))
        self.put("q", 'money = "10.20"\ncurrency = "INR"')
        self.assertIn("10 to 11 INR", price.page(price.read(self.folder), needs))

    def test_a_kind_says_at_least_when_something_in_it_is_unknown(self):
        self.put("one", 'hours = 1\nmoney = "10.00"\ncurrency = "INR"', "mp4")
        self.put("two", "", "mp4")
        self.put("song", "", "ogg")
        self.put("door", 'hours = 2\nmoney = "5.00"\ncurrency = "INR"')
        text = price.page(price.read(self.folder), {})
        self.assertIn("<td>film</td><td>2</td><td>0.0</td><td>at least 1</td><td>at least 10.00 INR</td>", text)
        self.assertIn("<td>sound</td><td>1</td><td>0.0</td><td>unknown</td><td>unknown</td>", text)
        self.assertIn("<td>picture</td><td>1</td><td>0.0</td><td>2</td><td>5.00 INR</td>", text)

    def test_the_dearest_are_ten_in_each_currency(self):
        for i in range(12):
            self.put(f"r{i}", f'money = "{i + 1}.00"\ncurrency = "INR"')
        self.put("song", 'money = "500.00"\ncurrency = "USD"', "ogg")
        dearest = price.page(price.read(self.folder), {}).split("The dearest")[1]
        self.assertIn("500.00 USD", dearest)
        self.assertEqual(10, dearest.count(" INR"))

    def test_a_record_that_cannot_be_right_is_refused_by_name(self):
        for cost, word in (('money = 12.5', "as a text"), ('money = "12.505"\ncurrency = "INR"', "cannot be"),
                           ('money = "-3"\ncurrency = "INR"', "cannot be"), ('money = "ten"', "not a number"),
                           ('money = "3"', "currency"), ('hours = -1', "cannot be"), ('money = "NaN"', "cannot be")):
            self.put("lamp", cost)
            with self.assertRaisesRegex(price.Refused, "lamp.*" + word, msg=cost):
                price.read(self.folder)

    def test_a_film_counts_once_with_all_its_files(self):
        self.put("yard", 'money = "1"\ncurrency = "INR"', "large.mp4", 500)
        (self.folder / "yard.mp4").write_bytes(b"x" * 300)
        (self.folder / "yard-two.webp").write_bytes(b"x" * 9)
        self.assertEqual([("yard", "film", 800, Decimal(1)), ("yard-two", "picture", 9, None)],
                         [(r["name"], r["kind"], r["bytes"], r["money"]) for r in price.read(self.folder)])


if __name__ == "__main__":
    unittest.main()

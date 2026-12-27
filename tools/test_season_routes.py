import tempfile
import unittest
from pathlib import Path
from runpy import run_path
from unittest.mock import patch
from xml.etree import ElementTree as ET

reader = run_path(str(Path(__file__).with_name("season_routes.py")))
verify = reader["verify"]
REV = "d" * 40
PACKS = [str(i) * 64 for i in range(7)]
# Independent bit strings per episode. One bit per definition, not per submission.
ROUTES = {
    "FIRST_RIGHT": ("firstRight", "111111111111111011", "1111111011111111", "111111111000000"),
    "SEEDED": ("seeded", "111111111111111011", "1111111011111111", "111110010011010"),
    "CUE": ("cue", "111111111111111111", "1111111101111111", "111111110100000"),
    "UNSIGNED": ("unsigned", "111111111111111011", "1111111011111111", "111111111000100"),
    "SWITCH_MISSED": ("switchMissed", "111111111111111011", "1111111011111111", "111111111010001"),
}


def fixture(folder, suite, routes):
    name = "studio.app." + suite
    root = ET.Element("testsuite", name=name, tests=str(len(routes)), errors="0", failures="0", skipped="0")
    lines = []
    for path in routes:
        method, first, third, fifth = ROUTES[path]
        ET.SubElement(root, "testcase", classname=name, name=method)
        seed = path == "SEEDED"
        bits = [first, "1" * 14, third, "1" * 15, fifth, "1" * 11 + ("0" if seed else "1")]
        groups = [",".join(str(i) for i, bit in enumerate(row) if bit == "1") for row in bits]
        count = sum(row.count("1") for row in bits)
        lines.append(f"settlements={path} revision={REV} packs={','.join(PACKS)} ids={'/'.join(groups)}")
        lines.append("renderedFallbacks=5 renderedFallbacksByLaneAndKind={body={}, event={app.notice=5}}")
        for i, row in enumerate(bits, 1):
            lines.append(f"episode={i} unseen={row.count('0')} recordedUnsettled=0")
        lines.append(f"seeded={str(seed).lower()} choices={count} submissions={108 if seed else count} "
                     f"definitions=90 skipped={90-count} pages=5 endings=6")
    ET.SubElement(root, "system-out").text = "\n".join(lines)
    xml = folder / f"TEST-{name}.xml"
    ET.ElementTree(root).write(xml)
    return xml


class Routes(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        self.main = fixture(self.folder, "SeasonUiSmokeTest", ["FIRST_RIGHT", "SEEDED"])
        self.more = fixture(self.folder, "SeasonBranchesTest", ["CUE", "UNSIGNED", "SWITCH_MISSED"])

    def test_routes(self):
        results = verify(self.folder, REV, PACKS)
        self.assertEqual([82, 81, 83, 83, 84], [len(ids) for ids, _ in results.values()])
        first, seed, a, b, c = (ids for ids, _ in results.values())
        self.assertEqual(85, len(first | seed))
        self.assertEqual(90, len((first - {(1, 0)}) | seed | a | b | c))
        self.assertEqual(89, len(first | seed | a | b | (c - {(5, 14)})))

    def test_union_after_route_validation(self):
        # Withhold the unique answer after XML and route equality have both passed.
        for replacement in (set(), {(5, 15)}):
            observed = []

            def withhold(*args):
                results = reader["read_suite"](*args)
                if "SWITCH_MISSED" in results:
                    ids, usage = results["SWITCH_MISSED"]
                    self.assertIn((5, 14), ids)
                    results["SWITCH_MISSED"] = (ids - {(5, 14)}) | replacement, usage
                observed.extend(ids for ids, _ in results.values())
                return results

            with self.subTest(replacement=replacement), patch.dict(verify.__globals__, read_suite=withhold):
                with self.assertRaises(ValueError):
                    verify(self.folder, REV, PACKS)
                self.assertEqual(5, len(observed))
                self.assertEqual(89 + len(replacement), len(set.union(*observed)))
            self.assertIn((5, 14), verify(self.folder, REV, PACKS)["SWITCH_MISSED"][0])

    def test_use_only_the_mounted_inputs(self):
        catalog = self.folder / "script/model/src/test/fixtures/catalog-ids.txt"
        catalog.parent.mkdir(parents=True)
        catalog.write_text("demo\n")
        title = self.folder / "build/titles/demo"
        (title / "s1").mkdir(parents=True)
        (title / "title.pack").write_bytes(b"header")
        for i in range(1, 7):
            (title / f"s1/e{i:02}.pack").write_bytes(bytes([i]))
        inputs = reader["mounted_packs"](self.folder)
        self.assertEqual(7, len(set(inputs)))
        first = title / "s1/e01.pack"
        first.write_bytes(b"different")
        self.assertNotEqual(inputs[1], reader["mounted_packs"](self.folder)[1])
        first.unlink()
        first.symlink_to(title / "title.pack")
        with self.assertRaises(ValueError):
            reader["mounted_packs"](self.folder)

    def test_reject_and_restore(self):
        for xml, before, after in [
            (self.main, "</testsuite>", '<x:testcase xmlns:x="urn:x"/></testsuite>'),
            (self.more, "</testsuite>", '<system-err>Exception in <x/>thread "shell" Oops</system-err></testsuite>'),
            (self.more, "</testsuite>", '<system-err>progress<x>settlements=STALE</x></system-err></testsuite>'),
            (self.main, "ids=0,1,", "ids=1,"),
            (self.more, ",10,14/", ",10/"),
            (self.main, "6,8,9", "6,7,9"),
            (self.more, "ids=0,1,", "ids=1,1,"),
            (self.main, "submissions=108", "submissions=81"),
            (self.more, "pages=5", "pages=4"),
            (self.main, "app.notice", "unknown"),
            (self.more, REV, "b" * 40),
            (self.main, PACKS[2], PACKS[3]),
            (self.more, "UNSIGNED", "CUE"),
            (self.main, 'errors="0"', 'errors="1"'),
            (self.more, "</system-out>", '</system-out><property name="choices" value="82"/>'),
        ]:
            with self.subTest(before=before):
                raw = xml.read_text()
                self.assertIn(before, raw)
                xml.write_text(raw.replace(before, after, 1))
                try:
                    with self.assertRaises(ValueError):
                        verify(self.folder, REV, PACKS)
                finally:
                    xml.write_text(raw)
                verify(self.folder, REV, PACKS)

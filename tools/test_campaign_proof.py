"""Only synthetic inputs. No campaign, title source, archive or device is needed."""
import contextlib
import gzip
import hashlib
import io
import json
import os
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

from slice_check import CAMPAIGN, checks, main, suite_check

HEAD = "a" * 40
METHOD = "shippingSeason"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def fixture(root, revision, *, layout=(("z", range(1, 7)), ("a", ()))):
    """Hash the selected episode files in the declared order, including for invalid layouts."""
    ids = root / "script/model/src/test/fixtures/catalog-ids.txt"
    ids.parent.mkdir(parents=True, exist_ok=True)
    ids.write_text("sample\nother\n")
    folder = root / "build/releaseTitles/sample"
    seasons = [dict(id=key, episodes=[dict(number=i) for i in numbers]) for key, numbers in layout]
    title = json.dumps(dict(release=True, manifest=dict(id="sample", seasons=seasons))).encode()
    body = gzip.compress(title, compresslevel=6, mtime=0)
    packs = {"title.pack": b"STPK\x01" + body[:9] + b"\xff" + body[10:]}
    for season in seasons:
        for entry in season["episodes"]:
            path = f"{season['id']}/e{entry['number']:02}.pack"
            packs[path] = path.encode()
    entries = []
    for name, raw in sorted({**packs, "catalog.days": bytes(24)}.items()):
        path = folder / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(raw)
        entries.append(dict(path=name, size=len(raw), sha256=sha(raw)))
    (folder / "index.json").write_text(json.dumps(dict(title="sample", files=entries)))
    metrics = b'{"runs":24000,"faults":0,"deadEnds":0,"ruleViolations":0,"elapsedMs":80000}'
    table = b"Sample table\n"
    reports = root / "build/reports"
    reports.mkdir(exist_ok=True)
    (reports / "campaign-final.json").write_bytes(metrics)
    (reports / "campaign-final.md").write_bytes(table)
    hashes = ",".join(map(sha, packs.values()))
    return f"campaignProof={revision} packs={hashes} metrics={sha(metrics)} table={sha(table)}"


class CampaignProofChecks(unittest.TestCase):
    def setUp(self):
        self.root = Path(self.enterContext(tempfile.TemporaryDirectory())).resolve()
        self.revision = self.enterContext(patch("slice_check.current_revision", return_value=HEAD))
        self.line = fixture(self.root, HEAD)
        self.packs = self.root / "build/releaseTitles/sample"
        self.module = self.root / "sim"
        source = self.module / "src/test/kotlin/studio/sim/FinalCampaignTest.kt"
        source.parent.mkdir(parents=True)
        source.write_text("package studio.sim\ninternal class FinalCampaignTest\n")
        self.path = self.module / "build/test-results/finalCampaign" / f"TEST-{CAMPAIGN}.xml"
        self.path.parent.mkdir(parents=True)
        self.suite = ET.Element("testsuite", name=CAMPAIGN, tests="1", failures="0", errors="0", skipped="0")
        self.case = ET.SubElement(self.suite, "testcase", classname=CAMPAIGN, name=METHOD + "()")
        self.out = ET.SubElement(self.suite, "system-out")
        self.out.text = "other output\n" + self.line + "\n"

    def check(self, expected):
        ET.ElementTree(self.suite).write(self.path)
        passed, message = suite_check(self.module, CAMPAIGN)
        self.assertIs(passed, expected)
        for token in (HEAD, "campaignProof", "other output", "sample", "packs="):
            self.assertNotIn(token, message)

    def test_one_passing_shipping_case_in_this_revision(self):
        self.check(True)
        for revision in (None, "b" * 40):
            self.revision.return_value = revision
            self.check(False)
        self.revision.return_value = HEAD
        self.case.set("name", "campaign")
        self.check(False)
        self.case.set("name", METHOD)
        self.check(True)
        self.suite.set("tests", "2")
        ET.SubElement(self.suite, "testcase", classname=CAMPAIGN, name="unrelated")
        self.check(False)

    def test_proof_is_unique_and_exact_only_in_direct_suite_output(self):
        for text in ("", "prefix " + self.line, self.line + " ", self.line + "\n" + self.line,
                     self.line.replace(HEAD, HEAD.upper()), self.line.replace(" packs=", "  packs=")):
            self.out.text = text
            self.check(False)
        self.out.text = self.line
        self.case.set("other", self.line)
        self.check(False)
        del self.case.attrib["other"]
        self.case.tail = "campaignProof=extra"
        self.check(False)
        self.case.tail = "campaignProof = stale"
        self.check(False)
        self.case.tail = None
        self.check(True)
        ET.SubElement(self.suite, "system-err").text = self.line
        self.check(False)
        self.out.text = ""
        self.check(False)

    def test_stale_campaign_attribute_or_property_invalidates_a_matching_line(self):
        stale = self.line.partition("=")[2].replace(HEAD, "b" * 40)
        properties = ET.SubElement(self.suite, "properties")
        for prefix in ("", "{urn:report}"):
            self.case.set(prefix + "campaignProof", stale)
            with self.subTest(attribute=prefix):
                self.check(False)
            del self.case.attrib[prefix + "campaignProof"]
            field = ET.SubElement(properties, prefix + "property", value=stale)
            for attr in ("name", "key"):
                field.set(prefix + attr, " campaignProof ")
                with self.subTest(property=prefix, field=attr):
                    self.check(False)
                del field.attrib[prefix + attr]
            field.set("name", "campaignProofNote")
            field.set("value", "checked campaignProof")
            self.check(True)

    def test_extra_elements_cannot_override_a_valid_campaign(self):
        for extra, accepted in (
            ('<campaignProof>stale</campaignProof>', False),
            ('<property><name>campaignProof</name><value>stale</value></property>', False),
            ('<r:campaignProof xmlns:r="urn:report">stale</r:campaignProof>', False),
            ('<property><key> campaign<b>Proof</b> </key></property>', False),
            ('<property><name>note</name><value>campaignProof</value></property>', True),
            ('<campaignProofNote>checked campaignProof</campaignProofNote>', True),
            ('<r:failure xmlns:r="urn:report"/>', False),
            ('<r:error xmlns:r="urn:report"/>', False),
            ('<r:skipped xmlns:r="urn:report"/>', False),
            ('<r:testcase xmlns:r="urn:report" name="other"/>', False),
            ('<r:system-err xmlns:r="urn:report">Exception in thread "main" java.lang.Error</r:system-err>', False),
            ('<r:system-out xmlns:r="urn:report">Exception in thread "main" java.lang.Error</r:system-out>', False),
            ('<r:system-err xmlns:r="urn:report">ordinary note</r:system-err>', True),
        ):
            element = ET.fromstring(extra)
            self.case.append(element)
            with self.subTest(extra=extra):
                self.check(accepted)
            self.case.remove(element)

    def test_all_raw_hashes_and_order_are_required(self):
        prefix, rest = self.line.split(" packs=")
        packed, reports = rest.split(" metrics=")
        hashes = packed.split(",")
        for changed in (hashes[:-1], hashes[::-1], hashes + hashes[:1], sorted(hashes)):
            self.out.text = f"{prefix} packs={','.join(changed)} metrics={reports}"
            self.check(False)
        self.out.text = self.line
        for path in [*self.packs.glob("**/*.pack"), *sorted((self.root / "build/reports").iterdir())]:
            data = path.read_bytes()
            path.write_bytes(data + b"\n")
            self.check(False)
            path.write_bytes(data)
        self.check(True)

    def test_matching_pack_hashes_still_require_one_continuous_season(self):
        for case, first, second in (
            ("split", (1, 2, 3), (1, 2, 3)),
            ("restart", (1, 2, 3, 4, 5), (1,)),
            ("continued", (1, 2, 3, 4, 5), (6,)),
            ("reordered", (1, 2, 4, 3, 5, 6), ()),
            ("skipped", (1, 2, 3, 4, 5, 7), ()),
        ):
            with self.subTest(layout=case):
                # Start with a fresh pack directory so no leftover file can cause the refusal.
                self.packs.rename(self.root / ("before-" + case))
                self.out.text = fixture(self.root, HEAD, layout=(("z", first), ("a", second)))
                self.check(False)

    def test_index_cannot_add_drop_redirect_or_repeat_a_pack(self):
        index = self.packs / "index.json"
        original = json.loads(index.read_bytes())
        rows = original["files"]
        index.write_text(json.dumps(dict(original, files=rows[::-1])))
        self.check(True)
        for changed in (rows[:-1], rows + rows[-1:], rows + [dict(rows[-1], path="z/e08.pack")],
                        rows[:-1] + [dict(rows[-1], path="z/e07.pack")],
                        [dict(row, sha256="0" * 64) for row in rows], [dict(row, size=True) for row in rows]):
            index.write_text(json.dumps(dict(original, files=changed)))
            self.check(False)
        index.write_text(json.dumps(original))
        extra = self.packs / "z/e07.pack"
        extra.write_bytes(b"extra")
        self.check(False)
        extra.unlink()
        self.check(True)
        real = self.packs / "z"
        outside = self.root / "moved"
        real.rename(outside)
        real.symlink_to(outside, target_is_directory=True)
        self.check(False)

    def test_rehashed_trailing_gzip_and_duplicate_season_are_still_rejected(self):
        # An internally consistent file hash cannot override the pack format.
        title = self.packs / "title.pack"
        index = self.packs / "index.json"
        original = title.read_bytes()
        rowset = json.loads(index.read_bytes())
        row = next(entry for entry in rowset["files"] if entry["path"] == title.name)
        decoded = json.loads(gzip.decompress(original[5:]))
        seasons = decoded["manifest"]["seasons"]
        seasons[1]["id"] = seasons[0]["id"]
        other = gzip.compress(json.dumps(decoded).encode(), compresslevel=6, mtime=0)
        for invalid in (original + original[5:], original[:15] + other[10:]):
            title.write_bytes(invalid)
            row.update(size=len(invalid), sha256=sha(invalid))
            index.write_text(json.dumps(rowset))
            self.out.text = self.line.replace(sha(original), sha(invalid))
            self.check(False)

    def test_report_link_rejected_even_if_bytes_match(self):
        table = self.root / "build/reports/campaign-final.md"
        copy = self.root / "copy"
        table.rename(copy)
        table.symlink_to(copy)
        self.check(False)

    def slice_spec(self):
        ET.ElementTree(self.suite).write(self.path)
        (self.root / "ledger.csv").write_text("id\nsample\n")
        (self.root / "facts.json").write_text('{"errors":0,"bindingErrors":0,"episodes":[]}')
        return dict(story=dict(report="facts.json", fields=[], episodes=[], errors=0),
                    suites={"sim": [CAMPAIGN]}, requiredMethods={CAMPAIGN: [METHOD]},
                    documents=dict(required=[]), ledger=dict(path="ledger.csv", count=1),
                    budgets=dict(campaign=dict(report="build/reports/campaign-final.json", exact=dict(faults=0))))

    def test_campaign_limits_use_the_exact_bytes_in_the_verified_marker(self):
        spec = self.slice_spec()
        metrics = self.root / spec["budgets"]["campaign"]["report"]
        raw = metrics.read_bytes()
        faulty = raw.replace(b'"faults":0', b'"faults":1')
        metrics.write_bytes(faulty)
        self.out.text = self.line.replace(sha(raw), sha(faulty))
        rows = checks(self.root, self.slice_spec())
        for name, passed, _ in rows:
            if name == CAMPAIGN:
                self.assertTrue(passed)
                metrics.write_bytes(raw)
                break
        else:
            self.fail("Missing campaign case")
        self.assertFalse({name: passed for name, passed, _ in rows}["campaign.faults"])

    def test_receipt_written_once_only_after_the_complete_slice_succeeds(self):
        spec = self.slice_spec()
        config = self.root / "docs/book1/slice.toml"
        config.parent.mkdir(parents=True)
        config.touch()
        dest = self.root / "private.json"
        self.enterContext(patch.dict(os.environ, STUDIO_CAMPAIGN_RECEIPT=str(dest)))
        self.enterContext(patch("slice_check.tomllib.load", return_value=spec))
        output = self.enterContext(contextlib.redirect_stdout(io.StringIO()))
        self.enterContext(contextlib.redirect_stderr(output))
        spec["ledger"]["count"] = 2
        self.assertEqual(main(self.root), 1)
        self.assertFalse(dest.exists())
        spec["ledger"]["count"] = 1
        self.assertEqual(main(self.root), 0)
        inventory = {"assets/titles/sample/" + p.relative_to(self.packs).as_posix(): sha(p.read_bytes())
                     for p in self.packs.rglob("*.pack")}
        self.assertEqual(json.loads(dest.read_bytes()), dict(revision=HEAD, packs=inventory))
        dest.write_text("existing")
        self.assertEqual(main(self.root), 1)
        self.assertEqual(dest.read_text(), "existing")
        self.assertNotIn("assets/titles", output.getvalue())
        self.assertNotIn(HEAD, output.getvalue())

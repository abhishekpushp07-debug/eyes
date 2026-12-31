from decimal import Decimal, localcontext
from hashlib import sha256
import json
from pathlib import Path
import subprocess
import sys
import unittest

import intake

LOCK = "synthetic-encoder=1\n"


def report(kind="clip", n=600, fps=30):
    def file(tag):
        return dict(width=720, height=1280, bytes=100, sha256=tag * 64, metadata_blocks=0)

    files = {"poster": file("a")}
    for side in ([540, 360] if kind == "clip" else [540]):
        files[str(side)] = dict(file("b" if side == 540 else "c"), width=side, codec="H.264", cfr=True,
                                fps=fps, frame_count=n, keyframes=list(range(0, n, fps // 2)), large_swings=[],
                                voice=dict(channels=1, hz=48000, lufs=-19.0, peak_dbtp=-2.1))
    if kind == "clip":
        files["strip"] = dict(file("d"), stills=list(range(0, n, fps)))
    return dict(synthetic=True, nobody_real=True, consent_ref=None, tool="fixture", model="synthetic",
                input_sha256="e" * 64, lock_sha256=sha256(LOCK.encode()).hexdigest(), files=files)


def submission(kind="clip"):
    take = dict(asset="sample", kind="voice", bytes=100000, sha256="1" * 64, frames=960000, rate=48000)
    rows = [
        dict(name=name, width=width, height=1280, bytes=100, sha256=tag * 64, voice=take.copy() if voice else None)
        for name, width, tag, voice in (("360", 360, "c", True), ("540", 540, "b", True),
                                        ("strip", 720, "d", False), ("poster", 720, "a", False))
    ]
    return dict(report=report(kind), checked_sources=[take], observations=rows if kind == "clip" else rows[1::2],
                lock=LOCK)


COMMAND = [sys.executable, "-B", str(Path(intake.__file__)), "test", "sample", "--as", "demo", "--kind", "clip",
           "--source", "generated", "--by", "fixture", "--licence", "test-only"]


def run(data, cmd=COMMAND):
    return subprocess.run(cmd, input=data, capture_output=True, timeout=5, check=False)


class VideoIntakeTest(unittest.TestCase):
    def test_twenty_seconds_canonical_metadata(self):
        for kind, sides in (("film", ("540",)), ("clip", ("360", "540"))):
            data = submission(kind)
            command = COMMAND.copy()
            command[command.index("clip")] = kind
            a = run(json.dumps(data).encode(), command)
            data["observations"].reverse()
            alternate = json.dumps(data, sort_keys=True, indent=2).replace("-19.0", "-1900e-2")
            b = run(alternate.encode(), command)
            for result in (a, b):
                self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(a.stdout, b.stdout)
            out = json.loads(a.stdout)
            self.assertEqual(out["status"], "SYNTHETIC_METADATA_ONLY")
            self.assertEqual(out["files"], data["report"]["files"])
            self.assertFalse(out.keys() & {"checked_sources", "observations", "lock"})
            if kind == "clip":
                self.assertEqual(len(out["files"]["strip"]["stills"]), 20)
            for side in sides:
                row = out["files"][side]
                self.assertEqual(row["width"], int(side))
                keys = row["keyframes"]
                self.assertEqual(max(b - a for a, b in zip(keys, keys[1:])), 15)

    def test_required_provenance_cli(self):
        for flag in ("--licence", "--source", "--by"):
            i = COMMAND.index(flag)
            for extra in ([], [flag, "  "]):
                result = run(json.dumps(submission()).encode(), COMMAND[:i] + extra + COMMAND[i + 2:])
                self.assertEqual(result.returncode, 2)
                self.assertFalse(result.stdout)

    def test_corrupt_input_and_duplicate_keys(self):
        for data in (b"{", b"[]", b'{"a":0,"a":1}', b"\xff"):
            result = run(data)
            self.assertEqual(result.returncode, 2)
            self.assertNotIn(b"Traceback", result.stderr)
            self.assertFalse(result.stdout)

    def test_duration_and_partial_strip(self):
        for kind, seconds in [("clip", 90), ("film", 120)]:
            intake.validate(report(kind, seconds * 30), kind)
            with self.assertRaisesRegex(ValueError, "duration"):
                intake.validate(report(kind, seconds * 30 + 1), kind)
        data = report(n=601)
        self.assertEqual(len(data["files"]["strip"]["stills"]), 21)
        intake.validate(data, "clip")
        data["files"]["strip"]["stills"].pop()
        with self.assertRaisesRegex(ValueError, "strip"):
            intake.validate(data, "clip")

    def test_strip_has_space_for_every_still(self):
        for n, width, height in ((600, 4, 5), (601, 7, 3), (601, 3, 7)):
            with self.subTest(n=n, width=width, height=height):
                data = report(n=n)
                strip = data["files"]["strip"]
                strip.update(width=width, height=height)
                intake.validate(data, "clip")
                strip.update(width=width * height - 1, height=1)
                with self.assertRaisesRegex(ValueError, "strip capacity"):
                    intake.validate(data, "clip")
        intake.validate(report("film"), "film")

    def test_exact_output_set(self):
        for name in ("poster", "360", "strip", "540"):
            data = report()
            del data["files"][name]
            with self.assertRaisesRegex(ValueError, "outputs"):
                intake.validate(data, "clip")
        with self.assertRaisesRegex(ValueError, "outputs"):
            intake.validate(report(), "film")

    def test_one_checksum_cannot_describe_conflicting_files(self):
        data = report()
        files = data["files"]
        strip = files["strip"]
        strip.update(width=4, height=5)
        intake.validate(data, "clip")
        strip["sha256"] = files["poster"]["sha256"]
        with self.assertRaisesRegex(ValueError, "conflicting file facts"):
            intake.validate(data, "clip")
        strip.update(width=720, height=1280)
        intake.validate(data, "clip")
        strip["bytes"] += 1
        with self.assertRaisesRegex(ValueError, "conflicting file facts"):
            intake.validate(data, "clip")
        data = report()
        data["files"]["360"]["sha256"] = data["files"]["540"]["sha256"]
        with self.assertRaisesRegex(ValueError, "conflicting file facts"):
            intake.validate(data, "clip")

    def test_odd_fps_and_final_visible_frame(self):
        data = report("film", n=25, fps=25)
        row = data["files"]["540"]
        row["keyframes"] = [0, 12]
        intake.validate(data, "film")
        for keys in ([0, 13], [0, 11], [1], [0, 0], [0, 25], [], [False, 12], [0, 12, 11]):
            row["keyframes"] = keys
            with self.assertRaises(ValueError):
                intake.validate(data, "film")

    def test_movie_dimensions_fit_the_avc1_header(self):
        for kind, side in (("clip", "360"), ("clip", "540"), ("film", "540")):
            data = report(kind)
            row = data["files"][side]
            for long_side, short_side in (("height", "width"), ("width", "height")):
                with self.subTest(kind=kind, side=side, long_side=long_side):
                    row[short_side] = int(side)
                    row[long_side] = 65535
                    intake.validate(data, kind)
                    row[long_side] += 1
                    with self.assertRaisesRegex(ValueError, "dimensions"):
                        intake.validate(data, kind)

    def test_flash_windows(self):
        request = submission()
        data = request["report"]
        row = data["files"]["360"]
        row["large_swings"] = [15, 25, 35, 45]
        intake.validate(data, "clip")
        for events in ([15, 25, 35, 44], list(range(0, 30, 3))):
            row["large_swings"] = events
            with self.assertRaisesRegex(ValueError, "flash rate"):
                intake.validate(data, "clip")
        result = run(json.dumps(request).encode())
        self.assertEqual(result.returncode, 2)
        self.assertIn(b"flash rate", result.stderr)
        self.assertFalse(result.stdout)

    def test_track_facts_and_metadata(self):
        for key, value in [("width", 541), ("codec", "x"), ("cfr", 1), ("frame_count", 599), ("fps", 31),
                           ("bytes", 0), ("metadata_blocks", 1), ("sha256", "x" * 64), ("voice", None)]:
            data = report()
            data["files"]["540"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                intake.validate(data, "clip")
        data = report()
        data["files"]["poster"]["location"] = "synthetic"
        with self.assertRaisesRegex(ValueError, "poster fields"):
            intake.validate(data, "clip")

    def test_voice_and_silence(self):
        data = report("film")
        row = data["files"]["540"]
        row["voice"]["lufs"] = -18.5
        intake.validate(data, "film")
        for key, value in (("lufs", -19.51), ("peak_dbtp", -2), ("peak_dbtp", float("-inf")),
                           ("lufs", float("nan")), ("channels", True), ("hz", 44100)):
            voice = row["voice"].copy()
            row["voice"][key] = value
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, key):
                intake.validate(data, "film")
            row["voice"] = voice
        row["voice"] = None
        intake.validate(data, "film")

    def test_cli_voice_limits_use_the_reported_decimal(self):
        raw = json.dumps(submission()).encode()
        for value in (b"-19.50000000000000000000000000000001", b"-18.49999999999999999999999999999999",
                      b"-1e999999999999999999999999"):
            with self.subTest(value=value):
                result = run(raw.replace(b"-19.0", value, 1))
                self.assertEqual(result.returncode, 2)
                self.assertFalse(result.stdout)
                self.assertNotIn(b"Traceback", result.stderr)
        peak = b"-2.00000000000000000000000000000001"
        raw = raw.replace(b"-19.0", b"-19.5", 1).replace(b"-19.0", b"-18.5", 1)
        result = run(raw.replace(b"-2.1", peak))
        self.assertEqual(result.returncode, 0, result.stderr)
        files = json.loads(result.stdout, parse_float=Decimal)["files"]
        for side, lufs in (("540", "-19.5"), ("360", "-18.5")):
            self.assertEqual(files[side]["voice"]["lufs"], Decimal(lufs))
            self.assertEqual(files[side]["voice"]["peak_dbtp"], Decimal(peak.decode()))

    def test_generated_only(self):
        for key, value in [("tool", " "), ("model", ""), ("synthetic", 1), ("nobody_real", False),
                           ("consent_ref", "test"), ("input_sha256", None), ("lock_sha256", "")]:
            data = report()
            data[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                intake.validate(data, "clip")


class OutputObservationTest(unittest.TestCase):
    def setUp(self):
        self.request = submission()
        self.data = self.request["report"]
        self.take, = self.request["checked_sources"]
        self.rows = self.request["observations"]

    def test_cli_requires_measured_outputs_and_exact_lock(self):
        cases = {"raw": self.data, "no take": self.request | {"checked_sources": []},
                 "no poster": self.request | {"observations": self.rows[:-1]},
                 "changed lock": self.request | {"lock": LOCK.rstrip()}, "empty lock": self.request | {"lock": ""}}
        for field in self.request:
            cases["missing " + field] = {k: v for k, v in self.request.items() if k != field}
        for case, request in cases.items():
            with self.subTest(case=case):
                result = run(json.dumps(request).encode())
                self.assertEqual(result.returncode, 2)
                self.assertFalse(result.stdout)
                self.assertNotIn(b"Traceback", result.stderr)

    def test_only_the_muxed_source_changes(self):
        intake.verify_outputs(self.data, "clip", [self.take], self.rows)
        original = run(json.dumps(self.request).encode())
        self.assertEqual(original.returncode, 0)
        for i in (0, 1):
            for key, value in (("sha256", "2" * 64), ("asset", "other"), ("bytes", 100001),
                               ("frames", 959999), ("rate", 48000.0)):
                self.rows[i]["voice"] = dict(self.take, **{key: value})
                if key == "sha256":
                    result = run(json.dumps(self.request).encode())
                    self.assertEqual(result.returncode, 2)
                    self.assertIn(b"mux source", result.stderr)
                    self.assertFalse(result.stdout)
                with self.subTest(i=i, key=key), self.assertRaisesRegex(ValueError, "mux source"):
                    intake.verify_outputs(self.data, "clip", [self.take], self.rows)
            self.rows[i]["voice"] = self.take.copy()

    def test_one_checked_source_and_exact_sample_count(self):
        for sources in ([], [self.take, self.take]):
            with self.assertRaisesRegex(ValueError, "source count"):
                intake.verify_outputs(self.data, "clip", sources, self.rows)
        for key, value, reason in (("frames", 959999, "duration"), ("rate", 44100, "rate"),
                                   ("kind", "cue", "identity"), ("bytes", True, "facts"), ("sha256", "", "sha256")):
            take = dict(self.take, **{key: value})
            for row in self.rows[:2]:
                row["voice"] = take.copy()
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, reason):
                intake.verify_outputs(self.data, "clip", [take], self.rows)

    def test_voice_receipt_uses_audio_asset_rules(self):
        for asset in ("v_1-a", "a" * 128, "1voice", "A", "voice 1", "a" * 129, "source", "output_sha256"):
            take = dict(self.take, asset=asset)
            for row in self.rows[:2]:
                row["voice"] = take.copy()
            with self.subTest(asset=asset):
                if asset in ("v_1-a", "a" * 128):
                    intake.verify_outputs(self.data, "clip", [take], self.rows)
                else:
                    with self.assertRaisesRegex(ValueError, "source identity"):
                        intake.verify_outputs(self.data, "clip", [take], self.rows)

    def test_voice_container_budget_uses_final_nine_decimal_seconds(self):
        for n, fps, limit in ((600, 30, 120000), (1, 30, 199), (2, 30, 400), (7, 128, 328)):
            data = report(n=n, fps=fps)
            take = dict(self.take, frames=n * 48000 // fps, bytes=limit)
            for row in self.rows[:2]:
                row["voice"] = take.copy()
            with self.subTest(n=n, fps=fps):
                intake.verify_outputs(data, "clip", [take], self.rows)
                take["bytes"] += 1
                for row in self.rows[:2]:
                    row["voice"]["bytes"] += 1
                with localcontext(prec=6), self.assertRaisesRegex(ValueError, "source budget"):
                    intake.verify_outputs(data, "clip", [take], self.rows)

    def test_exact_observations_and_file_facts(self):
        for rows in (self.rows[1:], self.rows + self.rows[:1], self.rows[1:] + self.rows[1:2]):
            with self.assertRaisesRegex(ValueError, "observation"):
                intake.verify_outputs(self.data, "clip", [self.take], rows)
        for i, row in enumerate(self.rows):
            for patch in (dict(width=row["height"], height=row["width"]), dict(bytes=99), dict(sha256="3" * 64)):
                rows = self.rows.copy()
                rows[i] = row | patch
                with self.subTest(i=i, patch=patch), self.assertRaisesRegex(ValueError, "observed file"):
                    intake.verify_outputs(self.data, "clip", [self.take], rows)

    def test_film_and_silence(self):
        data = report("film")
        rows = self.rows[1::2]
        intake.verify_outputs(data, "film", [self.take], rows)
        data["files"]["540"]["voice"] = None
        with self.assertRaisesRegex(ValueError, "unexpected voice"):
            intake.verify_outputs(data, "film", [], rows)
        rows[0]["voice"] = None
        intake.verify_outputs(data, "film", [], rows)


class DeliveryTest(unittest.TestCase):
    def setUp(self):
        self.request = submission()
        self.request["report"]["input_sha256"] = sha256(b"source").hexdigest()
        self.voice_bytes = b"v" * 100000
        source, = self.request["checked_sources"]
        source["sha256"] = sha256(self.voice_bytes).hexdigest()
        self.outputs = {}
        for row in self.request["observations"]:
            if row["voice"]:
                row["voice"] = source.copy()
            name = row["name"]
            payload = name.encode() + b":synthetic:0"
            self.outputs[name] = payload
            row.update(bytes=len(payload), sha256=sha256(payload).hexdigest())
            self.request["report"]["files"][name].update(bytes=row["bytes"], sha256=row["sha256"])
        self.accepted, self.pin, _ = self.accept()

    def consume(self, **overrides):
        args = dict(metadata=self.accepted, pin=self.pin, lock=LOCK, outputs=self.outputs,
                    title="test", asset_id="demo", kind="clip")
        return intake.consume_outputs(**(args | overrides))

    def accept(self, **overrides):
        args = dict(title="test", file="sample", asset_id="demo", kind="clip", source="generated",
                    by="fixture", licence="test-only", lock=LOCK, input_bytes=b"source",
                    checked_source=next(iter(self.request["checked_sources"]), None), outputs=self.outputs,
                    voice_bytes=self.voice_bytes)
        return intake.accept_outputs(json.dumps(self.request).encode(), **(args | overrides))

    def test_staged_voice_checked_before_mux(self):
        voice = self.voice_bytes
        for changed in (None, b"", voice[:-1], voice + b"x", voice[:-1] + b"x", bytearray(voice), memoryview(voice)):
            with self.subTest(form=type(changed)), self.assertRaisesRegex(ValueError, "voice bytes"):
                self.accept(voice_bytes=changed)
        source, = self.request["checked_sources"]
        source["bytes"] -= 1
        with self.assertRaisesRegex(ValueError, "voice bytes"):
            self.accept()
        for row in self.request["observations"]:
            if row["voice"]:
                row["voice"] = source.copy()
        with self.assertRaisesRegex(ValueError, "voice bytes"):
            self.accept()

    def test_voiced_preview_cannot_stand_in_for_acceptance(self):
        preview = run(json.dumps(self.request).encode())
        self.assertEqual(preview.returncode, 0, preview.stderr)
        self.assertNotIn("voice_receipt_policy", json.loads(preview.stdout))
        with self.assertRaisesRegex(ValueError, "voice receipt policy"):
            self.consume(metadata=preview.stdout, pin=sha256(preview.stdout).hexdigest())

    def test_different_checked_voice_cannot_reuse_the_same_pin(self):
        source, = self.request["checked_sources"]
        original = source.copy()
        replacement = self.voice_bytes[:-1] + b"x"
        source["sha256"] = sha256(replacement).hexdigest()
        for row in self.request["observations"]:
            if row["voice"]:
                row["voice"] = source.copy()
        with self.assertRaisesRegex(ValueError, "voice bytes"):
            self.accept()
        other, pin, _ = self.accept(voice_bytes=replacement)
        self.assertNotEqual(pin, self.pin)
        with self.assertRaisesRegex(ValueError, "metadata pin"):
            self.consume(metadata=other)
        with self.assertRaisesRegex(ValueError, "checked source"):
            self.accept(checked_source=original)

    def test_receipt_is_issued_only_for_exact_producer_inputs_and_outputs(self):
        metadata, pin, checked = self.accept()
        self.assertEqual((metadata, pin), (self.accepted, self.pin))
        for name, payload in self.outputs.items():
            self.assertIs(checked[name], payload)
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "output bytes"):
                self.accept(outputs=self.outputs | {name: payload[:-1] + b"1"})
        for patch in (dict(input_bytes=b"Source"), dict(input_bytes=bytearray(b"source")),
                      dict(checked_source=None), dict(lock=LOCK.rstrip()), dict(by=""), dict(source="other")):
            with self.subTest(fields=list(patch)), self.assertRaises(ValueError):
                self.accept(**patch)
        self.outputs.clear()
        self.assertEqual(checked["poster"], b"poster:synthetic:0")
        with self.assertRaises(TypeError):
            checked["poster"] = b"other"

    def test_previous_voice_receipts_need_producer_reacceptance(self):
        prior = json.loads(self.accepted)
        prior.pop("voice_receipt_policy", None)
        for change in ({}, {"voice_receipt_policy": "p38.02-v1"}, {"voice_receipt_policy": "unknown"}):
            old = (intake.canonical(prior | change) + "\n").encode()
            with self.subTest(change=change), self.assertRaisesRegex(ValueError, "voice receipt policy"):
                self.consume(metadata=old, pin=sha256(old).hexdigest())
        self.assertEqual(self.accept()[:2], (self.accepted, self.pin))

    def test_silent_film_has_no_checked_source(self):
        self.request["report"]["files"]["540"]["voice"] = None
        self.request["observations"] = self.request["observations"][1::2]
        self.request["observations"][0]["voice"] = None
        for name in ("strip", "360"):
            del self.request["report"]["files"][name], self.outputs[name]
        source = self.request["checked_sources"].pop()
        for extra in (b"", self.voice_bytes):
            with self.assertRaisesRegex(ValueError, "voice bytes"):
                self.accept(kind="film", voice_bytes=extra)
        self.voice_bytes = None
        metadata, pin, checked = self.accept(kind="film", checked_source=None)
        self.assertIsNone(json.loads(metadata)["voice_receipt_sha256"])
        self.assertNotIn("voice_receipt_policy", json.loads(metadata))
        self.assertEqual(self.consume(metadata=metadata, pin=pin, kind="film"), checked)
        with self.assertRaisesRegex(ValueError, "checked source"):
            self.accept(kind="film", checked_source=source)

    def test_full_bytes_even_when_headers_and_lengths_match(self):
        checked = self.consume()
        for name, payload in self.outputs.items():
            self.assertIs(checked[name], payload)
            for changed in (payload[:-1] + b"1", payload[:-1], bytearray(payload)):
                with self.subTest(name=name), self.assertRaisesRegex(ValueError, "output bytes"):
                    self.consume(outputs=self.outputs | {name: changed})
        self.outputs.clear()
        self.assertEqual(checked["360"], b"360:synthetic:0")
        with self.assertRaises(TypeError):
            checked["360"] = b"other"

    def test_accepted_identity_lock_and_exact_set(self):
        for patch in (dict(title="other"), dict(kind="film"), dict(asset_id="other"),
                      dict(metadata=self.accepted.rstrip()), dict(lock=LOCK.rstrip()),
                      dict(outputs=self.outputs | {"extra": b"!"}), dict(outputs={"540": self.outputs["540"]})):
            with self.subTest(fields=list(patch)), self.assertRaises(ValueError):
                self.consume(**patch)
        changed = self.outputs["360"][:-1] + b"1"
        digest = sha256(changed).hexdigest()
        self.request["report"]["files"]["360"]["sha256"] = digest
        self.request["observations"][0]["sha256"] = digest
        other = run(json.dumps(self.request).encode())
        self.assertEqual(other.returncode, 0, other.stderr)
        with self.assertRaisesRegex(ValueError, "metadata pin"):
            self.consume(metadata=other.stdout, outputs=self.outputs | {"360": changed})

    def test_film_and_raw_report(self):
        raw = json.dumps(self.request["report"]).encode()
        with self.assertRaisesRegex(ValueError, "output identity"):
            self.consume(metadata=raw, pin=sha256(raw).hexdigest())
        del self.request["report"]["files"]["360"], self.request["report"]["files"]["strip"]
        self.request["observations"] = self.request["observations"][1::2]
        outputs = {key: self.outputs[key] for key in ("540", "poster")}
        with self.assertRaisesRegex(ValueError, "voice bytes"):
            self.accept(kind="film", outputs=outputs, voice_bytes=None)
        metadata, pin, _ = self.accept(kind="film", outputs=outputs)
        checked = self.consume(metadata=metadata, pin=pin, kind="film", outputs=outputs)
        self.assertEqual(checked, outputs)

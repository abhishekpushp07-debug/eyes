import base64
from io import BytesIO
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import unittest
from unittest.mock import patch

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from build import RULES, build, payload

VALID = b"""minVersion = 2
sampling = 0.25
notice = "sample_maintenance"
off = { scene3d = ["SampleModel"], video = "*" }
release = {}
"""
GENERATE = """
const options = JSON.parse(process.argv[2])
const {privateKey, publicKey} = require('node:crypto').generateKeyPairSync(process.argv[1], options)
process.stdout.write(JSON.stringify([
  privateKey.export({type:'pkcs8', format:'pem'}),
  publicKey.export({type:'spki', format:'pem'})
]))
"""
VERIFY = """
const [key, doc] = JSON.parse(require('node:fs').readFileSync(0))
process.exitCode = require('node:crypto').verify('sha256', Buffer.from(doc.payload, 'base64'),
    key, Buffer.from(doc.signature, 'base64')) ? 0 : 1
"""


def pair(kind, **options):
    return json.loads(subprocess.check_output(["node", "-e", GENERATE, kind, json.dumps(options)]))


class Configuration(unittest.TestCase):
    def test_signed_bytes_and_tampering(self):
        private, public = pair("rsa", modulusLength=2048)
        output = BytesIO()
        with patch.dict(os.environ, L3_TEST_RSA_PEM=private):
            build(BytesIO(VALID), output)
        envelope = json.loads(output.getvalue())
        body = base64.b64decode(envelope["payload"], validate=True)
        self.assertEqual(json.loads(body), {
            "minVersion": 2, "sampling": 0.25, "notice": "sample_maintenance",
            "off": {"scene3d": ["SampleModel"], "video": "*"}, "release": {},
        })
        self.assertNotIn(b" ", body)
        for expected in (0, 1):
            result = subprocess.run(["node", "-e", VERIFY], input=json.dumps([public, envelope]).encode())
            self.assertEqual(result.returncode, expected)
            envelope["payload"] = base64.b64encode(body.replace(b"0.25", b"0.75")).decode()

    def test_inert_fixture_and_bounds(self):
        with (TOOLS / "prod.toml").open("rb") as source:
            self.assertEqual(json.loads(payload(source)), {"minVersion": 1, "sampling": 0, "off": {}, "release": {}})
        for rate in (b"0", b"1", b"1.0"):
            self.assertEqual(json.loads(payload(BytesIO(VALID.replace(b"0.25", rate))))["sampling"], float(rate))

    def test_only_the_version_floor_changes(self):
        original = json.loads(payload(BytesIO(VALID)))
        for version in (1, 3, 2147483647):
            source = VALID.replace(b"minVersion = 2", f"minVersion = {version}".encode())
            self.assertEqual(json.loads(payload(BytesIO(source))), dict(original, minVersion=version))

    @patch.dict(os.environ, L3_TEST_RSA_PEM="unused")
    @patch("build.subprocess.run")
    def test_reject_before_signing(self, signer):
        for old, values in (
            (b"minVersion", [b"price", b"consent", b"cadence", b"on"]),
            (b"= 2", [b"= 0", b"= 2147483648", b"= true", b"= 1.0"]),
            (b"0.25", [b"2.0", b"-0.01", b"1.00000000000000001", b"nan", b"+inf", b"false", b'"0.1"']),
            (b'"sample_maintenance"', [b'"free text"', b'["sample_maintenance"]']),
            (b"scene3d", [b"other"]),
            (b'["SampleModel"]', [b"true", b'"SampleModel"', b"[]", b'["*"]', b'["Other"]',
                                  b'["SampleModel","SampleModel"]', b"[{}]"]),
            (b"{}", [b"[]", b"{ unknown = 42 }"]),
            (VALID, [VALID + b"story = 0", VALID + b"sampling = 1", VALID + b"\xff", VALID + b" " * 8192]),
        ):
            for bad in values:
                with self.subTest(field=old, value=bad[:30]):
                    output = BytesIO()
                    with self.assertRaises(ValueError):
                        build(BytesIO(VALID.replace(old, bad)), output)
                    self.assertEqual(output.getvalue(), b"")
                    signer.assert_not_called()

    def test_delay_only_on_synthetic_ticks(self):
        with patch.dict(RULES, unreleased={"sample": 7}, max_release_ms=10):
            for tick in (b"7", b"10", b"6", b"11", b"true", b"7.5"):
                source = BytesIO(VALID.replace(b"{}", b"{ sample = " + tick + b" }"))
                if tick in (b"7", b"10"):
                    self.assertEqual(json.loads(payload(source))["release"], {"sample": int(tick)})
                else:
                    with self.assertRaises(ValueError):
                        payload(source)

    def test_signing_failure_has_no_output(self):
        weak, _ = pair("rsa", modulusLength=1024)
        other, _ = pair("ec", namedCurve="prime256v1")
        for key in ("", "invalid", weak, other):
            with patch.dict(os.environ, L3_TEST_RSA_PEM=key):
                output = BytesIO()
                with self.assertRaises(ValueError):
                    build(BytesIO(VALID), output)
                self.assertEqual(output.getvalue(), b"")

    def test_no_pem_private_key_in_proposal(self):
        marker = re.compile(rb"-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----")
        for path in TOOLS.parents[1].rglob("*"):
            if path.is_file():
                self.assertIsNone(marker.search(path.read_bytes()), path.name)


if __name__ == "__main__":
    unittest.main()

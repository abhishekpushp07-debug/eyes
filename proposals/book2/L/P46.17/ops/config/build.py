import base64
from decimal import Decimal, InvalidOperation
import json
import os
from pathlib import Path
import subprocess
import tomllib
from typing import BinaryIO

with Path(__file__).with_name("schema.toml").open("rb") as schema:
    RULES = tomllib.load(schema)

REQUIRED = {"minVersion", "sampling", "off", "release"}
SIGN = """
const crypto = require('node:crypto')
const bytes = require('node:fs').readFileSync(0)
const key = crypto.createPrivateKey(process.env.L3_TEST_RSA_PEM)
if (key.asymmetricKeyType !== 'rsa' || !(key.asymmetricKeyDetails.modulusLength >= 2048)) process.exit(1)
process.stdout.write(crypto.sign('sha256', bytes, {key, padding:crypto.constants.RSA_PKCS1_PADDING}))
"""


def payload(source: BinaryIO) -> bytes:
    size = RULES["max_source_bytes"]
    raw = source.read(size + 1)
    if len(raw) > size:
        raise ValueError("configuration too large")
    try:
        data = tomllib.loads(raw.decode("utf-8"), parse_float=Decimal)
    except (ValueError, InvalidOperation, RecursionError) as error:
        raise ValueError("invalid TOML") from error

    if not REQUIRED <= data.keys() <= REQUIRED | {"notice"}:
        raise ValueError("configuration keys")
    version = data["minVersion"]
    if type(version) is not int or not RULES["min_version"] <= version <= RULES["max_version"]:
        raise ValueError("minVersion")
    rate = data["sampling"]
    if (type(rate) not in (Decimal, int) or not Decimal(rate).is_finite()
            or not 0 <= rate <= Decimal(str(RULES["sampling_ceiling"]))):
        raise ValueError("sampling")
    data["sampling"] = float(rate)
    if "notice" in data and data["notice"] not in RULES["notices"]:
        raise ValueError("notice")

    off = data["off"]
    if type(off) is not dict or not off.keys() <= set(RULES["features"]):
        raise ValueError("off")
    for models in off.values():
        if models == "*":
            continue
        if (type(models) is not list or not models or any(model not in RULES["models"] for model in models)
                or len(set(models)) != len(models)):
            raise ValueError("off models")
        models.sort()

    release = data["release"]
    floors = RULES["unreleased"]
    if type(release) is not dict or not release.keys() <= floors.keys():
        raise ValueError("release")
    for episode, date in release.items():
        if type(date) is not int or not floors[episode] <= date <= RULES["max_release_ms"]:
            raise ValueError("release date")
    return json.dumps(data, sort_keys=True, separators=(",", ":"), allow_nan=False).encode()


def build(source: BinaryIO, target: BinaryIO) -> None:
    body = payload(source)
    key = os.environ.get("L3_TEST_RSA_PEM")
    if not key:
        raise ValueError("missing fixture key")
    env = {"PATH": os.environ["PATH"], "L3_TEST_RSA_PEM": key}
    result = subprocess.run(["node", "-e", SIGN], input=body, env=env, capture_output=True)
    if result.returncode:
        raise ValueError("fixture signing failed")
    envelope = {"payload": base64.b64encode(body).decode(), "signature": base64.b64encode(result.stdout).decode()}
    target.write(json.dumps(envelope, separators=(",", ":")).encode())

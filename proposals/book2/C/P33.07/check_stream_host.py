"""Offline check for the generated test host. Pass the pinned technical checkout as the only argument."""
import hashlib
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
tech = Path(sys.argv[1]).resolve()
script = here / "prepare_stream_host.py"
patch = (here / "DefaultGrammar.patch").read_text()
inputs = (here / "technical.sha256").read_text()


def run(folder, diff, manifest, reason):
    (folder / script.name).write_bytes(script.read_bytes())
    (folder / "DefaultGrammar.patch").write_text(diff)
    (folder / "technical.sha256").write_text(manifest)
    host = folder / "host"
    result = subprocess.run([sys.executable, folder / script.name, tech, host], capture_output=True, text=True)
    if reason:
        if result.returncode != 1 or reason not in result.stderr:
            raise AssertionError((reason, result.returncode, result.stderr))
    elif result.returncode:
        raise AssertionError(result.stderr)
    return {p.name: p.read_bytes() for p in host.iterdir()}


with TemporaryDirectory() as tmp:
    folder = Path(tmp)
    mismatch = "generated stream host mismatch"
    for diff, manifest, reason in (
        (patch.split("@@ -162", 1)[0], inputs, mismatch),
        (patch.replace('"stream"', '"other"'), inputs, mismatch),
        (patch.replace('labels("external")', 'labels("missing")'), inputs, "default grammar patch failed"),
        (patch, inputs.rstrip().rsplit("\n", 1)[0], mismatch),
        (patch, "0" * 64 + inputs[64:], "technical source mismatch"),
    ):
        if run(folder, diff, manifest, reason):
            raise AssertionError("partial host after " + reason)
    files = run(folder, patch, inputs, "")
    listing = "".join(f"{hashlib.sha256(files[name]).hexdigest()}  {name}\n" for name in sorted(files))
    expected = "bf6cee1f1f548331701c4adc7a9ffc7d5f1a70e5231a3765bf54ef655bf61522"
    if hashlib.sha256(listing.encode()).hexdigest() != expected:
        raise AssertionError("unexpected output")
    if run(folder, patch, inputs, "use an empty directory") != files:
        raise AssertionError("occupied host changed")
    print(f"{len(files)} exact outputs, 5 failures with empty hosts, 1 occupied host preserved")

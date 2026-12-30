"""Prepare a serialization-free JVM slice from the pinned technical checkout. No upstream writes."""
import hashlib
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

# SHA-256 of the sorted sha256sum lines for the 17 generated files, using basenames.
HOST_SHA256 = "bf6cee1f1f548331701c4adc7a9ffc7d5f1a70e5231a3765bf54ef655bf61522"

root, destination = map(Path, sys.argv[1:])
here = Path(__file__).resolve().parent
destination.mkdir(parents=True, exist_ok=True)
if any(destination.iterdir()):
    raise SystemExit("use an empty directory for generated technical inputs")
files = {}
for line in (here / "technical.sha256").read_text().splitlines():
    digest, name = line.split("  ")
    data = (root / name).read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit(f"technical source mismatch {name}")
    files[Path(name).name] = data.decode()

with TemporaryDirectory(dir=destination.parent) as scratch:
    output = Path(scratch) / "host"
    output.mkdir(mode=0o700)
    for name, source in files.items():
        if name in ("Apps.kt", "Body.kt", "Op.kt"):
            source = source[source.index("package "):].split("internal fun ValidationScope.checkApps")[0]
            source = re.sub(r"(?m)^import .*?(?:Serializer|kotlinx.serialization|ValidationScope).*\n", "", source)
            source = re.sub(r"(?m)^ *@(?:Serializable|SerialName|EncodeDefault)(?:\(.*\))?(?:\n| )", "", source)
            source = source.replace(", ExperimentalSerializationApi::class", "")
        elif name == "FrozenCollections.kt":
            source = "\n".join(s for s in source.splitlines() if s.startswith(("package ", "internal fun "))) + "\n"
        elif name in ("EventGrammar.kt", "DefaultGrammar.kt"):
            if name == "DefaultGrammar.kt":
                diff = here / "DefaultGrammar.patch"
                target = output / name
                target.write_text(source)
                result = subprocess.run(["patch", "--batch", "--quiet", "--fuzz=0", str(target), str(diff)])
                if result.returncode:
                    raise SystemExit("default grammar patch failed")
                source = target.read_text()
            # Exercise default rules only. Accept the app list directly, excluding custom rules and card series.
            source = source.replace("import studio.script.model.TitleManifest", "import studio.script.model.AppDef")
            source = source.replace("title: TitleManifest", "apps: List<AppDef>").replace("title.apps", "apps")
            source = source.replace("appRules(title)", "appRules(apps)")
            source = source.replace("defaultRules(title)", "defaultRules(apps)")
            source = re.sub(r"(?m)^ +title\.(cardSeries|eventPatterns).*\n", "", source)
        (output / name).write_text(source)

    # A successful patch can omit an entire hunk. Check the bytes after all rewrites.
    manifest = "".join(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n" for p in sorted(output.iterdir()))
    if hashlib.sha256(manifest.encode()).hexdigest() != HOST_SHA256:
        raise SystemExit("generated stream host mismatch")
    output.replace(destination)
print(f"{len(files)} verified technical inputs, serialization-free model, patched default rules only")

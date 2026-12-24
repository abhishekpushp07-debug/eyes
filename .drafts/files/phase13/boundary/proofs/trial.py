"""Prepare isolated variants and validate the release proof artifacts without invoking Gradle."""
import gzip
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = Path("/workspace/runB")
HOSTS = {ROOT / "host", ROOT / "durable-host"}
RUNS = HERE / "runs"
IDENTITY = "app.northquay.daybook"
LABEL = "Northquay"
RES = Path("app/src/main/res")
MARK = "STUDIO_PLACEHOLDER_ICON"
EXCLUDED = {".git", ".gradle", ".kotlin", "build", "builders", ".idea", ".github", ".githooks"}
GATES = [
    "build-logic/convention/src/main/kotlin/CheckIdentityTask.kt",
    "build-logic/convention/src/main/kotlin/CheckReleaseContentsTask.kt",
    "build-logic/convention/src/main/kotlin/SizeReportTask.kt",
    "build-logic/convention/src/main/kotlin/StudioAndroidAppPlugin.kt",
    "build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt",
    "app/build.gradle.kts",
    "app/proguard-rules.pro",
    "build-logic/convention/build.gradle.kts",
    "gradle/libs.versions.toml",
    "config/genericity/seed.txt",
    "app/src/main/AndroidManifest.xml",
    "titles/_template/title.toml",
]
IDENTITY_FILES = {
    "gradle.properties", str(RES / "values/strings.xml"),
    *(str(RES / "drawable" / f"ic_launcher_{layer}.xml")
      for layer in ("foreground", "background", "monochrome")),
}


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def gate_hashes(root):
    return {name: sha(root / name) for name in GATES}


def eligible(rel):
    parts = rel.parts
    if any(p.lower() in EXCLUDED for p in parts):
        return False
    if rel.name in {"local.properties", "signing.properties", ".env"}:
        return False
    if rel.suffix.lower() in {".jks", ".p12", ".pfx", ".key", ".keystore", ".pem", ".der", ".patch", ".bundle", ".zip", ".apk", ".aab", ".log"}:
        return False
    if parts[0] == "titles":
        return (str(rel) == "titles/_template/title.toml"
                or (parts[:3] == ("titles", "_fixtures", "mini") and rel.suffix in (".toml", ".story")))
    if any(p in parts for p in ("golden", "screenshots", "snapshots")):
        return False
    return parts[0] != "docs"


def temporary_identity(root):
    values = root / "gradle.properties"
    text = values.read_text()
    for name, replacement in [("applicationId", IDENTITY), ("appName", LABEL)]:
        text, count = re.subn(rf"^studio\.{name}=.*$", f"studio.{name}={replacement}", text, flags=re.M)
        require(count == 1, "The original identity must have exactly one value per property.")
    values.write_text(text)
    strings = root / RES / "values/strings.xml"
    tree = ET.parse(strings)
    matches = [e for e in tree.getroot() if e.tag == "string" and e.text == MARK]
    require(len(matches) == 1, "The source placeholder marker was absent or ambiguous.")
    tree.getroot().remove(matches[0])
    tree.write(strings, encoding="utf-8", xml_declaration=True)
    for layer in ("background", "foreground", "monochrome"):
        name = f"ic_launcher_{layer}.xml"
        dest = root / RES / "drawable" / name
        art = HERE / "art" / name
        ET.parse(art)
        require(sha(dest) != sha(art), "Test icon must replace every original layer.")
        shutil.copyfile(art, dest)


def prepare(source="host"):
    host = ROOT / source
    require(host in HOSTS and host.resolve() == host, "Select host or durable-host under the run directory.")
    top = subprocess.check_output(["git", "--no-optional-locks", "-C", str(host), "rev-parse", "--show-toplevel"], text=True).strip()
    require(Path(top) == host, "Expected an independent host checkout.")
    RUNS.mkdir(exist_ok=True)
    require(RUNS.resolve() == RUNS, "Trial output must stay inside the private proof directory.")
    trial = Path(tempfile.mkdtemp(prefix="trial-", dir=RUNS))
    origin = trial / "original"
    origin.mkdir()
    paths = subprocess.check_output([
        "git", "--no-optional-locks", "-C", str(host), "ls-files", "-z", "--cached", "--others", "--exclude-standard",
        "--", ".", ":(exclude,glob)**/builders/**",
    ]).split(b"\0")
    hashes = {}
    for name in paths:
        if not name:
            continue
        rel = Path(name.decode())
        require(not rel.is_absolute() and ".." not in rel.parts, "Invalid source path.")
        if not eligible(rel):
            continue
        src = host / rel
        if not src.exists():
            continue
        require(src.resolve() == src and src.is_file(), "A source path is not a regular local file.")
        dest = origin / rel
        dest.parent.mkdir(exist_ok=True, parents=True)
        shutil.copy(src, dest)
        hashes[str(rel)] = sha(dest)
    require((origin / "gradle/wrapper/gradle-wrapper.jar").is_file(), "Gradle wrapper is missing.")
    require((origin / "titles/_fixtures/mini/title.toml").is_file(), "The mini fixture is missing.")
    require((origin / "titles/_template/title.toml").is_file(), "The template id is unavailable.")
    require(MARK in (origin / RES / "values/strings.xml").read_text(), "Expected the product icon guard.")
    for variant in ("positive", "negative", "solo"):
        dest = trial / variant
        shutil.copytree(origin, dest)
        if variant != "solo":
            temporary_identity(dest)
        require(gate_hashes(dest) == gate_hashes(host), "A production gate differs from the host.")
    expected = {name: sha(trial / "positive" / name) for name in IDENTITY_FILES}
    require(all(value != hashes[key] for key, value in expected.items()), "The trial changed fewer than five identity files.")
    require(all(sha(host / name) == digest for name, digest in hashes.items()), "Host changed during preparation.")
    metadata = {"source": host.name, "example": expected, "head": subprocess.check_output(["git", "--no-optional-locks", "-C", str(host), "rev-parse", "HEAD"], text=True).strip(),
                "files": hashes, "gates": gate_hashes(origin), "identity": IDENTITY}
    (trial / "manifest.json").write_text(json.dumps(metadata, indent=2, sort_keys=True) + "\n")
    print(trial)


def validate(trial):
    require(trial.parent == RUNS and trial.name.startswith("trial-"), "Refusing to run outside a private trial.")
    data = json.loads((trial / "manifest.json").read_text())
    for variant in ("original", "positive", "negative", "solo"):
        directory = trial / variant
        require(directory.resolve() == directory, "Unexpected linked trial directory.")
        require(gate_hashes(directory) == data["gates"], "Product gates changed after preparation.")
        if "example" in data:
            require((ROOT / data["source"]) in HOSTS, "Unrecognized input host.")
            require(set(data["example"]) == IDENTITY_FILES, "Unexpected identity override.")
            release = variant in {"positive", "negative"}
            for name, original in data["files"].items():
                expected = data["example"].get(name, original) if release else original
                file = directory / name
                require(file.resolve() == file and file.is_relative_to(directory) and eligible(Path(name))
                        and file.is_file() and sha(file) == expected, f"Changed input in {variant}: {name}")
        guard = MARK in (directory / RES / "values/strings.xml").read_text()
        require(guard == (variant in {"original", "solo"}), "Unexpected test identity state.")
    for name in ("positive", "negative"):
        require(f"studio.applicationId={IDENTITY}" in (trial / name / "gradle.properties").read_text(),
                "Unexpected application id.")
        require(not re.search(r"^studio\.(?:solo|titles)=", (trial / name / "gradle.properties").read_text(), re.M),
                "Release tests require an unselected title set.")
    return data


def inject(trial):
    folder = trial / "original/build/releaseTitles/mini"
    packs = sorted(folder.rglob("*.pack"))
    require(len(packs) == 3 and (folder / "title.pack").is_file(), "Strict compilation did not produce three packs.")
    for pack in packs:
        data = pack.read_bytes()
        require(data[:4] == b"STPK", "Unexpected pack format.")
        body = json.loads(gzip.decompress(data[5:]))
        require(body.get("header", body).get("release") is True, "Refusing to use a development pack.")
    dest = trial / "negative/app/src/release/assets/titles/mini"
    for pack in packs:
        output = dest / pack.relative_to(folder)
        output.parent.mkdir(exist_ok=True, parents=True)
        if not output.exists():
            shutil.copyfile(pack, output)
        require(sha(pack) == sha(output), "The negative fixture differs from its strict compiler output.")
    print("Three release-mode fixture packs staged in the negative project.")


def verify_apk(trial, variant):
    folder = trial / variant
    kind = "debug" if variant == "solo" else "release"
    apk = folder / f"app/build/outputs/apk/{kind}/app-{kind}.apk"
    require(apk.is_file(), "Expected APK was not generated.")
    with zipfile.ZipFile(apk) as z:
        files = [n for n in z.namelist() if n.startswith("assets/titles/") and not n.endswith("/")]
        if variant == "positive":
            require(not files, "Positive measurement unexpectedly includes title assets.")
        elif variant == "negative":
            staged = folder / "app/src/release"
            expected = sorted(str(p.relative_to(staged)) for p in (staged / "assets/titles/mini").rglob("*.pack"))
            require(len(expected) == 3 and sorted(files) == expected, "The negative APK must contain only mini packs.")
            for path in expected:
                require(z.read(path) == (staged / path).read_bytes(), "Negative APK fixture byte mismatch.")
        else:
            require("assets/titles/mini/title.pack" in files and all(n.startswith("assets/titles/mini/") for n in files),
                    "Solo debug assets did not contain exactly one title.")
    print(apk)


def verify_size(trial):
    pos = trial / "positive"
    report = pos / "build/reports/size.md"
    bundle = pos / "app/build/outputs/bundle/release/app-release.aab"
    require(report.is_file() and bundle.is_file(), "Missing release size report or AAB.")
    text = report.read_text()
    rows = re.findall(r"^\| (arm64-v8a|armeabi-v7a) \| (\d+) \| (\d+) \|$", text, re.M)
    require(len(rows) == 2 and {r[0] for r in rows} == {"arm64-v8a", "armeabi-v7a"}, "Missing device rows.")
    require(text.count("### Ten largest files") == 2 and text.count("| Category | Bytes |") == 2,
            "Missing per-device category or largest-file tables.")
    with zipfile.ZipFile(bundle) as archive:
        require(not any(p.startswith("base/assets/titles/") for p in archive.namelist()), "AAB includes title assets.")
    for abi, total, base in rows:
        require(int(base) > 0 and int(total) > 0, "Blank size measurement.")
        print(f"{abi} total={total} bytes base={base} bytes")
    shutil.copyfile(report, trial / "size.md")


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "prepare":
        prepare(sys.argv[2] if len(sys.argv) > 2 else "host")
    else:
        trial = Path(sys.argv[2]).resolve()
        validate(trial)
        if cmd == "inject":
            inject(trial)
        elif cmd == "apk":
            verify_apk(trial, sys.argv[3])
        elif cmd == "size":
            verify_size(trial)
        elif cmd != "validate":
            raise SystemExit("Unknown operation.")

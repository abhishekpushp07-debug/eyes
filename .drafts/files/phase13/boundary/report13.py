#!/usr/bin/env python3
"""P13.25 evidence summary. No commands run and no raw test output or story data are copied."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile
from statistics import median
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
RUN = HERE.parents[1]
cli = argparse.ArgumentParser(description=__doc__)
cli.add_argument("--root", type=Path, default=RUN / "host")
cli.add_argument("--log", type=Path, action="append", help="Gradle execution log, repeat oldest first")
cli.add_argument("--xml-dir", type=Path, action="append", default=[], help="Additional verification XML directory")
for flag in ("trial", "gate-log", "device-log", "size-report", "solo-log", "solo-dex", "solo-apk", "solo-xml", "budget-xml"):
    cli.add_argument("--" + flag, type=Path)
cli.add_argument("--output", type=Path, default=HERE / "phase-13-report.md")
args = cli.parse_args()
root = args.root.resolve()
if not args.trial:
    pointer = RUN / "phase13/release-trial-path"
    if pointer.is_file():
        candidate = Path(pointer.read_text().strip()).resolve()
        if candidate.parent == HERE / "proofs/runs" and candidate.name.startswith("trial-"):
            args.trial = candidate
if args.output.resolve().is_relative_to(root):
    cli.error("Review the report outside the checkout before integration.")
out = ["# Phase 13 · Studio hub and startup", ""]
emit = out.append
pending = "Pending"


def read(path):
    return path.read_text(errors="replace") if path and path.is_file() else ""


def table(header, rows):
    emit("| " + " | ".join(header) + " |")
    emit("|" + " --- |" * len(header))
    for row in rows:
        emit("| " + " | ".join(map(str, row)) + " |")
    emit("")


def checked_task(log, task):
    matches = re.findall(r"^> Task :" + re.escape(task) + r"(?: ([A-Z-]+))?\s*$", log, re.M)
    if not matches:
        return pending
    state = matches[-1]
    if state in ("FAILED", "SKIPPED", "NO-SOURCE"):
        return state.lower().capitalize()
    return "Passed" if re.search(r"^BUILD (?:SUCCESSFUL|FAILED)", log, re.M) else "Incomplete log"


gate = read(args.gate_log)
default_logs = [RUN / "logs" / name for name in (
    "13-record", "durable-build", "13-debug", "13-frames", "13-test", "durable-frames", "13-marker", "13-lint")]
logs = [read(f) for f in (args.log or default_logs)] + [gate]
gate_status = checked_task(gate, "gate")
if "BUILD SUCCESSFUL" not in gate:
    gate_status = "Failed" if "BUILD FAILED" in gate else pending
emit(f"**Full build gate** — {gate_status}.\n")
emit("This report separates the hub test run, the restored-save integration and the signed release trial. "
     "A passing individual task does not establish that its surrounding build passed.\n")
emit("## JVM results\n")
suites = ("Manifest AppGraph Startup Plugins PluginWiring RootState HubController TitleBoot UnavailableLibrary "
          "SessionHolder SettingsSession DebugRobot CrashGuard Recovery WindowPolicy SystemHooks Links "
          "SoloRoot RootHostRestore BootFlow HubShots TitleShots SettingsShots ProblemsShots HubFlowShots HubMotionShots")
expected = [name + "Test" for name in suites.split()]
modules = ("app", "ui/hub", "ui/phone", "platform")
# Preserve the archived hub build when the later solo run replaces app XML in the checkout.
complete = RUN / "phase13/evidence/complete"
durable = RUN / "durable-state/evidence/frames"
dirs = [root / name / "build/test-results/testDebugUnitTest" for name in modules] + [complete] + args.xml_dir
records = {}
for directory in dirs:
    if directory.resolve().is_relative_to(RUN / "durable-state/evidence"):
        # Integration evidence is reported separately with a strict frames-only allowlist.
        continue
    if "recordShots" in directory.parts:
        continue
    for path in directory.glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        name = suite.get("name", "").split(".")[-1]
        if name in expected and len(suite.findall("testcase")) == int(suite.get("tests","0")):
            records[name] = suite


def counts(name):
    doc = records[name]
    tests, failures, errors, skipped = (int(doc.get(k, "0")) for k in ("tests", "failures", "errors", "skipped"))
    return tests - failures - errors - skipped, tests, failures + errors, skipped


def passed(name, cases):
    if name not in records or counts(name)[2:] != (0, 0):
        return False
    return set(cases) <= {e.get("name") for e in records[name].findall("testcase")}


if records:
    total = [sum(counts(n)[i] for n in records) for i in range(4)]
    emit(f"The hub test run passed {total[0]} of {total[1]} checks in {len(records)} suites. "
         f"Failures or errors {total[2]}. Skipped {total[3]}.\n")
    table(("Test suite", "Passed", "Run", "Failures or errors", "Skipped"),
          [(n, *counts(n)) for n in expected if n in records])
missing = [n for n in expected if n not in records]
if missing:
    emit("No verification XML was supplied for " + ", ".join(missing) + ".\n")
if passed("StartupTest", ["firstFrameComposesWithoutOpeningFiles"]):
    emit("The first hub composition completed with zero file-space calls on the main dispatcher.\n")
if passed("BootFlowTest", ["libraryToLockedPhoneAndBack", "savedSelectionRebuildsAnIndependentReader"]):
    emit("Both Robolectric walks passed, including activity restoration with a new reader.\n")
emit("## Save integration\n")
frame_groups = {
    "app": ("AppGraphTest", "BootFlowTest", "ManifestTest", "SessionHolderTest", "StartupTest", "TitleBootTest"),
    "engine": ("AutosaveTest", "InputDurabilityTest", "TitleSessionTest"),
    "sim": ("SaveFuzzTest",),
}
frame_rows = []
frame_passed = "BUILD SUCCESSFUL" in read(RUN / "logs/durable-frames")
for module, classes in frame_groups.items():
    for name in classes:
        src = durable / module / f"TEST-studio.{module}.{name}.xml"
        if not src.is_file():
            frame_passed = False
            continue
        suite = ET.parse(src).getroot()
        cases = suite.findall("testcase")
        if (not cases or len(cases) != int(suite.get("tests", "0")) or
                any(int(suite.get(key, "0")) for key in ("failures", "errors", "skipped")) or
                any(c.find("failure") is not None or c.find("error") is not None or c.find("skipped") is not None for c in cases)):
            frame_passed = False
        frame_rows.append((name, len(cases)))
if frame_passed:
    total = sum(n for _, n in frame_rows)
    emit(f"The separate save integration passed {total}/{total} tests across {len(frame_rows)} suites. "
         "Its activity and boot checks repeat some of the hub coverage and are counted separately.\n")
    table(("Restored-save suite", "Passed"), frame_rows)
else:
    emit("The complete passing save-integration run is pending.\n")


def boot_measurement(xml, label):
    if not xml or not xml.is_file():
        return False
    candidate = ET.parse(xml).getroot()
    if (candidate.get("name") != "studio.app.SavedBootBudgetTest" or
            candidate.get("tests") != "1" or len(candidate.findall("testcase")) != 1 or
            any(int(candidate.get(k, "0")) for k in ("errors", "skipped"))):
        return False
    stdout = candidate.findtext("system-out", "")
    measured = re.search(r"Midpoint boot median (\d+(?:\.\d+)?)(ns|us|µs|μs|ms|s) over (\d+) reads", stdout)
    slot = re.search(r"Saved at op (\d+) of (\d+) after (\d+) inputs", stdout)
    if not measured:
        return False
    amount, unit, trials = measured.groups()
    milliseconds = float(amount) * {"ns": 1e-6, "us": 1e-3, "µs": 1e-3, "μs": 1e-3, "ms": 1, "s": 1000}[unit]
    failed = any(int(candidate.get(k,"0")) for k in ("failures", "errors")) or milliseconds >= 120
    outcome = "failed" if failed else "passed"
    details = ""
    if slot:
        position, size, accepted = slot.groups()
        details = f" The save was at operation {position} of {size} after {accepted} accepted inputs."
    emit(f"{label} {outcome} the JVM boot budget of under 120 ms. "
         f"The median was {amount} {unit} across {trials} reads.{details}\n")
    return True


baseline = RUN / "durable-state/evidence/midpoint/app/TEST-studio.app.SavedBootBudgetTest.xml"
first = boot_measurement(baseline, "The midpoint run under load")
if args.budget_xml and (not first or args.budget_xml.resolve() != baseline.resolve()):
    if not boot_measurement(args.budget_xml, "The separate retest" if first else "The midpoint run"):
        emit("No valid median was recorded for the requested boot measurement.\n")
elif not first:
    emit("Mid-episode JVM boot median is pending. The target is under 120 ms.\n")

emit("## Visual verification\n")
shots = []
snapshot_evidence = json.loads(read(HERE / "hub-snapshot-evidence.json") or "{}")
for name in ("app", "ui/hub"):
    module = root / name
    files = {p.name: p.stat().st_size for p in (module / "src/test/snapshots").glob("*.png")}
    results = {}
    for path in sorted((module / "build/test-results/testDebugUnitTest/roborazzi").glob("*.json"),
                       key=lambda f: f.stat().st_mtime_ns):
        data = json.loads(path.read_text())
        filename = Path(data.get("golden_file_path", "")).name
        if filename in files:
            results[filename] = data.get("type")
    archived = snapshot_evidence.get(name, {})
    if not results and files and len(files) == len(archived):
        checked = {}
        for filename in files:
            entry = archived.get(hashlib.sha256(filename.encode()).hexdigest(), {})
            data = (module / "src/test/snapshots" / filename).read_bytes()
            if (entry.get("image") == hashlib.sha256(data).hexdigest() and
                    re.fullmatch(r"[a-f0-9]{64}", entry.get("evidence",""))):
                checked[filename] = entry.get("result")
        if len(checked) == len(files):
            results = checked
    unchanged = sum(status == "unchanged" for status in results.values())
    shots.append((name, len(files), sum(files.values()), unchanged if results else pending))
table(("Module", "Stored images", "Bytes", "Verified unchanged"), shots)
emit("## Build checks\n")
checks = []
for task in ("checkModuleGraph", "checkGenericity", "composeReportCheck", "app:compileBenchmarkKotlin",
             "app:assembleDebug", "app:lintDebug", "app:verifyShots", "ui:hub:verifyShots"):
    observed = [checked_task(log, task) for log in logs]
    checks.append((f"`:{task}`", next((x for x in reversed(observed) if x != pending), pending)))
table(("Gradle task", "Outcome"), checks)
lint = root / "app/build/reports/lint-results-debug.xml"
warning_ids = set()
if lint.is_file():
    diagnostics = ET.parse(lint).findall("issue")
    warning_ids = {d.get("id") for d in diagnostics if d.get("severity") == "Warning"}
    errors = sum(d.get("severity") in {"Error", "Fatal"} for d in diagnostics)
    warnings = sum(d.get("severity") == "Warning" for d in diagnostics)
    hints = sum(d.get("severity") in {"Hint", "Information"} for d in diagnostics)
    icons = sum("icon" in d.get("id","").lower() for d in diagnostics)
    emit(f"Debug Android lint reported {errors} errors, {warnings} warnings and {hints} hints. "
         f"Icon-specific detectors reported {icons} issues.\n")
    if (any(d.get("id") == "ObsoleteSdkInt" and d.find("location") is not None and
            d.find("location").get("file","").endswith("/mipmap-anydpi-v26") for d in diagnostics) and
            any(d.get("id") == "UnusedResources" and "launcher_review" in d.get("message","")
                for d in diagnostics)):
        emit("Two resource warnings concern the redundant API 26 qualifier and the intentionally "
             "unused placeholder marker that the release identity check reads.\n")
edges = read(root / "app/build/reports/graph/dependencies.txt")
if edges:
    direct = set(re.findall(r"^:app (\S+)", edges, re.M))
    emit(f"The generated app graph has {len(direct)} direct dependencies. "
         f"Hub module present — {'yes' if ':ui:hub' in direct else 'no'}.\n")


def proof(name):
    if not args.trial:
        return pending
    manifest = args.trial / (name + ".sha256")
    lines = read(manifest).splitlines()
    if not lines:
        return pending
    if len(lines) != (3 if name == "positive" else 1):
        return "Incomplete"
    expected_paths = {
        "positive": {"positive/app/build/outputs/apk/release/app-release.apk",
                     "positive/app/build/outputs/bundle/release/app-release.aab", "size.md"},
        "negative": {"negative/app/build/outputs/apk/release/app-release.apk"},
        "solo": {"solo/app/build/outputs/apk/debug/app-debug.apk"},
    }[name]
    for line in lines:
        digest, path = line.split(maxsplit=1)
        src = Path(path).resolve()
        if not src.is_relative_to(args.trial.resolve()) or not src.is_file():
            return "Missing artifact"
        relative = str(src.relative_to(args.trial.resolve()))
        if relative not in expected_paths:
            return "Unexpected artifact"
        expected_paths.remove(relative)
        if hashlib.sha256(src.read_bytes()).hexdigest() != digest:
            return "Hash mismatch"
    text = read(args.trial / (name + ".log"))
    runlog = read(args.trial / ("proof-" + name + ".log"))
    cert = f"Verified {name} APK against the external trial certificate" in runlog
    if name == "negative":
        valid = (cert and "Verified negative" in runlog and
                 "Three release-mode fixture packs staged" in runlog and
                 "BUILD SUCCESSFUL" in read(args.trial / "compile-mini.log") and
                 "Release contains unrequested fixture" in text and "BUILD FAILED" in text and
                 "Execution failed for task ':app:checkReleaseContentsRelease'" in text)
    elif name == "positive":
        classes = defined_classes(args.trial / "positive-dex-packages.txt")
        valid = (cert and "BUILD SUCCESSFUL" in text and bool(classes) and "Release APKs inspected=1" in text and
                 any(line in ("Verified positive", "Verified verify-positive") for line in runlog.splitlines()) and
                 not any(re.search(r"(?:^|[./])(?:debug|gallery)(?:[./]|$)", c) for c in classes))
    else:
        valid = "BUILD SUCCESSFUL" in text and bool(read(args.trial / (name + "-dex-packages.txt")))
    return "Verified" if valid else "Incomplete"


def defined_classes(path):
    return {line.split()[-1] for line in read(path).splitlines()
            if len(line.split()) >= 6 and line.split()[:2] == ["C","d"]}


def solo_evidence():
    build = read(args.solo_log or RUN / "logs/13-solo")
    dex = args.solo_dex or RUN / "logs/13-solo-dex"
    apk = args.solo_apk or root / "app/build/outputs/apk/debug/app-debug.apk"
    xml = args.solo_xml or root / "app/build/test-results/testDebugUnitTest/TEST-studio.app.SoloRootTest.xml"
    if not build or not dex.is_file() or not apk.is_file() or not xml.is_file():
        return pending, None
    if ("BUILD SUCCESSFUL" not in build or checked_task(build, "app:assembleDebug") != "Passed" or
            checked_task(build, "app:testDebugUnitTest") != "Passed" or dex.stat().st_mtime_ns < apk.stat().st_mtime_ns):
        return "Incomplete", None
    suite = ET.parse(xml).getroot()
    if (suite.get("name") != "studio.app.SoloRootTest" or int(suite.get("tests", "0")) < 1 or
            any(int(suite.get(k,"0")) for k in ("failures","errors","skipped"))):
        return "Unverified root", None
    classes = defined_classes(dex)
    if not classes or not any(c.startswith("studio.app.") for c in classes):
        return "Incomplete DEX record", None
    if any(re.search(r"^studio[./]ui[./]hub(?:[./]|$)", c) for c in classes):
        return "Hub code present", None
    with zipfile.ZipFile(apk) as z:
        files = [n for n in z.namelist() if n.startswith("assets/titles/") and not n.endswith("/")]
    if "assets/titles/mini/title.pack" not in files or not all(n.startswith("assets/titles/mini/") for n in files):
        return "Unexpected title selection", None
    return "Verified", (len(classes), apk.stat().st_size)


emit("## Packaging and size\n")
marker = read(args.trial / "marker.log") if args.trial else ""
rejected = any("replace the placeholder icon" in s and "BUILD FAILED" in s and
               "Execution failed for task ':app:checkIdentity'" in s for s in logs + [marker, read(RUN / "logs/13-marker")])
positive, negative = proof("positive"), proof("negative")
if positive == "Verified" and {"ExportedContentProvider", "DataExtractionRules"} <= warning_ids:
    merged = args.trial / "positive/app/build/intermediates/packaged_manifests/release/processReleaseManifestForPackage/AndroidManifest.xml"
    if merged.is_file():
        application = ET.parse(merged).find("application")
        expected_backup = {"backupAgent": "studio.app.SaveBackupAgent", "fullBackupOnly": "true",
                           "dataExtractionRules": "@xml/data_extraction_rules", "fullBackupContent": "@xml/backup_rules"}
        if (application is not None and not application.findall("provider") and
                all(application.get("{http://schemas.android.com/apk/res/android}" + key) == item
                    for key,item in expected_backup.items())):
            emit("Two manifest warnings came from the earlier debug host. The provider entry removes "
                 "inherited providers, and the packaged release manifest contains none. The release "
                 "trial includes the selective backup agent, legacy backup rules and Android 12+ "
                 "cloud and device-transfer rules.\n")
solo, solo_counts = solo_evidence()
table(("Release or solo check", "Evidence"), [
    ("Placeholder icon rejected", "Verified" if rejected else pending),
    ("Signed release and package scan", positive),
    ("Unrequested fixture rejected", negative),
    ("Solo debug APK without hub code", solo),
])
if solo_counts:
    classes, apk_size = solo_counts
    emit(f"The solo debug APK measured {apk_size:,} bytes. Its only title was mini. "
         f"APK Analyzer identified {classes:,} defined classes and zero hub classes. SoloRootTest passed.\n")
sizes = []
if positive == "Verified":
    trial = args.trial
    apk = trial / "positive/app/build/outputs/apk/release/app-release.apk"
    bundle = trial / "positive/app/build/outputs/bundle/release/app-release.aab"
    size_file = trial / "size.md"
    if args.size_report and args.size_report.read_bytes() != size_file.read_bytes():
        cli.error("The supplied size report differs from the verified release manifest.")
    with zipfile.ZipFile(apk) as z, zipfile.ZipFile(bundle) as aab:
        if any(e.startswith("assets/titles/") for e in z.namelist()) or any(
                e.startswith("base/assets/titles/") for e in aab.namelist()):
            cli.error("The base release has title assets.")
    classes = len(defined_classes(trial / "positive-dex-packages.txt"))
    emit(f"The title-free signed APK measured {apk.stat().st_size:,} bytes. Its release bundle measured "
         f"{bundle.stat().st_size:,} bytes. APK Analyzer found {classes:,} class definitions, including "
         "zero debug or gallery classes. The signing certificate matched the temporary test key.\n")
    emit("The isolated release used a temporary application identity and test icon. "
         "It predates the hub safe-inset padding and input shielding fixes. "
         "These sizes and signatures apply only to that trial.\n")
    rows = re.findall(r"^\| (arm64-v8a|armeabi-v7a) \| (\d+) \| (\d+) \|$", read(size_file), re.M)
    if len(rows) == 2 and {r[0] for r in rows} == {"arm64-v8a", "armeabi-v7a"}:
        sizes = rows
    if negative == "Verified":
        bad = trial / "negative/app/build/outputs/apk/release/app-release.apk"
        with zipfile.ZipFile(apk) as a, zipfile.ZipFile(bad) as b:
            extra = set(b.namelist()) - set(a.namelist())
            same = all(n in b.namelist() and a.read(n) == b.read(n) for n in a.namelist())
            if not (len(extra) == 3 and all(n.startswith("assets/titles/mini/") and n.endswith(".pack") for n in extra) and same):
                cli.error("The deliberately failing APK changed more than the three fixture packs.")
        emit(f"The signed rejection case measured {bad.stat().st_size:,} bytes. It added only three release-mode "
             "fixture packs. All original entries were byte-identical. The release content task rejected the unrequested fixture.\n")
emit("Bundletool estimated the following downloads for API 35 at 420 dpi with the en-US locale.\n")
table(("ABI", "Download bytes", "Base bytes without titles"), [
    next(((abi, f"{int(total):,}", f"{int(base):,}") for key, total, base in sizes if key == abi and min(int(total), int(base)) > 0),
         (abi, pending, pending)) for abi in ("arm64-v8a", "armeabi-v7a")])
emit("The arm64 base download budget is 15 MB, including 6.5 MB for the 3D stack.\n")

emit("## Device measurements\n")
shell_proof = read(HERE / "proofs/cold-start-sandbox.log")
script_path = RUN / "final13/tools/device/cold-start.sh"
shell_cases = set(re.findall(r"^PASS ([a-z_]+)$",shell_proof,re.M))
expected_cases = set("help too_many offline missing invalid_package install_failure stop_failure unknown "
                     "warm hot bad_status no_total bad_pid retained dropped no_state stale_ready".split())
if (script_path.is_file() and shell_cases == expected_cases and
        f"PASS bash syntax {hashlib.sha256(script_path.read_bytes()).hexdigest()}" in shell_proof and
        "All synthetic cases passed. No device data measured." in shell_proof):
    emit("The cold-start script passed Bash syntax validation and 17 simulated ADB cases. "
         "The cases checked launch counts, median calculations, cache handling and rejection of "
         "stale timing data. They produced no phone measurements.\n")
device = read(args.device_log)
rows = []
miss = False
for mode, title, floor, ref in (("library", "Cold start to hub", 700, 400), ("mini", "Cold start to mini ready", 900, 500)):
    sample = re.findall(rf"^{mode}\s+(\d+)/10\s+([\d.]+) ms\s+filesystem caches (?:dropped|retained)", device, re.M)
    complete = [int(i) for i, _ in sample] == list(range(1, 11))
    observed = median(float(ms) for _, ms in sample) if complete else None
    rows.append((title, floor, ref, f"{observed:g}" if complete else "Pending device"))
    miss |= complete and observed > floor * 1.2
table(("Measurement", "Floor target, ms", "Reference target, ms", "Median of 10, ms"), rows)
emit("Run `tools/device/cold-start.sh` on a benchmark phone. Mini timing includes cold process startup. "
     "The title-open budget applies to reaching the lock screen.\n")
if miss:
    emit("A floor target was exceeded by more than 20%. Capture the three longest startup trace sections before tuning.\n")
emit("Pending device checks include installing and opening the debug hub, checking ten launches for StrictMode "
     "violations and confirming debug autoplay reaches the end.\n")
args.output.write_text("\n".join(out), encoding="utf-8")
print(f"{len(records)} suites, {len(sizes)} ABI rows, gate {gate_status.lower()}. Wrote {args.output}")

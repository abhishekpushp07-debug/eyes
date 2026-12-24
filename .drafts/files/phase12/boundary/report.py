#!/usr/bin/env python3
"""Read-only P12.25 audit. Outputs default to this private staging folder, outside the repository."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import struct
import sys
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
RUN = HERE.parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--root", type=Path, default=RUN / "kit", help="Gradle project root")
for option in ["aar", "xml", "snapshots", "graph", "runtime-log", "compose-log", "compose-dir", "gate-log"]:
    parser.add_argument("--" + option, type=Path)
parser.add_argument("--output", type=Path, default=HERE / "phase-12-report.md")
parser.add_argument("--audit-json", type=Path, default=HERE / "phase-12-inputs.json")
parser.add_argument("--strict", action="store_true", help="Exit 2 for missing inputs, failed checks or incomplete evidence")
args = parser.parse_args()
root = args.root.resolve()
kit = root / "ui/kit"
src = kit / "src"
code = src / "main/kotlin/studio/ui/kit"
tokens = code / "tokens"
build = kit / "build"
aar = args.aar or build / "outputs/aar/kit-release.aar"
xml = args.xml or build / "test-results/testDebugUnitTest"
snapshots = args.snapshots or src / "test/snapshots"
graph = args.graph or build / "reports/graph/dependencies.txt"
compose_dir = args.compose_dir or build / "compose-reports"
runtime_log = args.runtime_log or RUN / "logs/12-runtime"
compose_log = args.compose_log or args.gate_log or RUN / "logs/12-trial"
for dest in (args.output, args.audit_json):
    if dest.resolve().is_relative_to(root):
        parser.error("Write the report outside the checkout, then review it before integration.")
issues, report, audit = [], [], {"inputs": {}}
emit = report.append


def warn(text):
    if text not in issues:
        issues.append(text)


def read(path):
    return path.read_text(encoding="utf-8") if path and path.is_file() else ""


def input_file(key, path):
    if path and path.is_file():
        audit["inputs"][key] = {"path": str(path), "sha256": hashlib.sha256(path.read_bytes()).hexdigest()}
        return True
    audit["inputs"][key] = {"path": str(path) if path else None, "missing": True}
    return False


def names(text, pattern):
    return sorted(set(re.findall(pattern, text, re.M)))


def inventory():
    groups = {}
    for label, stem, typename in [
        ("Colours", "Colors", "Color"),
        ("Typography", "Type", "TextStyle"),
        ("Dimensions", "Dimens", "Dp"),
        ("Shapes", "Shapes", "Shape"),
        ("Motion", "Motion", "MotionSpec"),
        ("Haptics", "Haptics", "HapticSpec"),
        ("Sound cues", "Sounds", "String"),
    ]:
        f = tokens / (stem + ".kt")
        input_file(stem, f)
        groups[label] = names(read(f), rf"^    (?:public )?val (\w+): {typename}\b")
        if not groups[label]:
            warn(f"Missing {label.lower()} declarations in {f.name}.")
    if groups["Colours"] != names(read(tokens / "TokenNames.kt"), r'put\("(\w+)"\)'):
        warn("Colour declarations and registered setters disagree.")
    icons = names(read(code / "icons/Icons.kt"), r"public val (\w+): ImageVector\b")
    components = "\n".join(read(f) for f in sorted((code / "components").glob("*.kt")))
    public = names(components, r"^public fun (?:[\w.]+\.)?([A-Z]\w*)\(")
    overlays = sorted(re.findall(r"^public class (\w+)\(\n(?:    .*\n)*\) : Overlay\b", components, re.M))
    sample_src = read(src / "debug/kotlin/studio/ui/kit/gallery/GallerySamples.kt")
    gallery = names(sample_src, r'^    ([A-Z_]+)\("')
    audit.update(tokens=groups, icons=icons, components=public, overlays=overlays, gallery=gallery)
    emit("## Kit inventory\n")
    emit("| Group | Named tokens |\n| --- | ---: |")
    for label, items in groups.items():
        emit(f"| {label} | {len(items)} |")
    emit(f"| **Total** | **{sum(map(len, groups.values()))}** |\n")
    emit(f"The kit has {len(public)} named public component functions, {len(overlays)} overlay models, "
         f"{len(icons)} vector icons and {len(gallery)} debug gallery samples. "
         "Overloads count once. Theme and reduced-motion variants share token names.\n")
    emit("The component functions are " + ", ".join(f"`{n}`" for n in public) + ".\n")
    return gallery


def junit():
    docs = {}
    for f in sorted(xml.glob("TEST-*.xml")):
        doc = ET.parse(f).getroot()
        if not doc.get("name", "").startswith("studio.ui.kit."):
            continue
        docs[doc.get("name").split(".")[-1]] = doc
        input_file("JUnit/" + f.name, f)
    totals = {k: sum(int(d.get(k, 0)) for d in docs.values()) for k in ("tests", "failures", "errors", "skipped")}
    audit.update(junit=totals, test_suites=sorted(docs))
    emit("## JVM checks and visual comparisons\n")
    if xml.name == "recordShots":
        warn("Record-mode results cannot establish screenshot verification.")
    if not docs:
        warn("The debug unit-test XML is unavailable.")
        emit("The debug unit-test results are pending.\n")
    else:
        emit(f"The supplied {xml.name} XML covers {totals['tests']} tests in {len(docs)} suites with "
             f"{totals['failures']} failures, {totals['errors']} errors and {totals['skipped']} skipped.\n")
        if any(totals[k] for k in ("failures", "errors", "skipped")):
            warn("The supplied kit test run has failures, errors or skipped tests.")
    for suite in ("ColorsTest", "KitShotsTest", "InsetsTest", "ListsTest", "PhoneFrameShotsTest"):
        if suite not in docs:
            warn(f"No verification XML for {suite}.")
    return docs


def snapshot_inventory(gallery, docs):
    test = next(src.rglob("KitShotsTest.kt"))
    src_text = read(test)
    motions = names(src_text, r"^    ([A-Z_]+)\(MotionTokens::")
    limit_match = re.search(r"BYTE_LIMIT = ([\d_]+)L", src_text)
    limit = int(limit_match.group(1).replace("_", "")) if limit_match else 60000
    expected = {(x.lower(), theme, scale) for x in gallery for theme in ("night", "notnight")
                for scale in ("1.0", "1.3", "1.5")}
    strips = {(m.lower(), v) for m in motions for v in ("normal", "reduced")}
    files = sorted(snapshots.rglob("*.png"))
    matrix, movement = [], []
    sizes = {}
    for f in files:
        with f.open("rb") as stream:
            header = stream.read(24)
        if len(header) != 24 or not header.startswith(b"\x89PNG\r\n\x1a\n"):
            warn(f"Invalid PNG header in {f.name}.")
            continue
        dims = struct.unpack(">II", header[16:24])
        sizes[f.name] = f.stat().st_size
        input_file("snapshots/" + f.name, f)
        match = re.fullmatch(r"kit-(.+)-w(\d+)dp-h(\d+)dp-(notnight|night)-([.\d]+)\.png", f.name)
        if match:
            name, width, height, theme, scale = match.groups()
            if dims != (int(width), int(height)):
                warn(f"Dimensions disagree with the file name in {f.name}.")
            strip = tuple(name.rsplit("-", 1))
            if strip in strips:
                movement.append((strip, f.name))
            elif (name, theme, scale) in expected:
                matrix.append(((name, theme, scale), f.name))
            else:
                warn(f"Unrecognised matrix entry {f.name}.")
        elif f.name.startswith("kit-"):
            warn(f"Unexpected kit screenshot name {f.name}.")
    if len(sizes) != len(files) or not files:
        warn("The screenshot inventory contains missing or repeated image names.")
    if len(matrix) != len(expected) or {x for x, _ in matrix} != expected:
        warn(f"Gallery matrix coverage is {len(matrix)} of {len(expected)}.")
    if len(movement) != len(strips) or {x for x, _ in movement} != strips:
        warn(f"Motion strip coverage is {len(movement)} of {len(strips)}.")
    partitions = {"Gallery matrix": [n for _, n in matrix], "Motion strips": [n for _, n in movement]}
    excluded = {n for group in partitions.values() for n in group}
    partitions["Component and layout tests"] = sorted(set(sizes) - excluded)
    emit("| Kit goldens | Images | Bytes | Largest image in bytes |\n| --- | ---: | ---: | ---: |")
    stats = {}
    for key, group in list(partitions.items()) + [("Total", list(sizes))]:
        block = [sizes[n] for n in group]
        stats[key] = dict(count=len(block), bytes=sum(block), largest=max(block, default=0))
        emit(f"| {key} | {len(block)} | {sum(block):,} | {max(block, default=0):,} |")
    emit("")
    oversize = [n for n, size in sizes.items() if size >= limit]
    if oversize:
        warn(f"{len(oversize)} kit goldens reach or exceed {limit:,} bytes.")
    emit(f"The gallery matrix covers {len(matrix)} of {len(expected)} theme and scale combinations. "
         f"The motion set covers {len(movement)} of {len(strips)} normal and reduced-motion strips. "
         f"Images at or above {limit:,} bytes total {len(oversize)}.\n")
    evidence = {}
    for f in sorted((xml / "roborazzi").glob("*.json")):
        item = json.loads(f.read_text())
        name = Path(item.get("golden_file_path", "")).name
        if name in sizes:
            evidence.setdefault(name, set()).add(item.get("type", "unknown"))
    same = {name for name, result in evidence.items() if result == {"unchanged"}}
    if same != set(sizes) or not sizes:
        warn(f"Roborazzi unchanged records cover {len(same)} of {len(sizes)} stored kit goldens.")
    verification = (f"Roborazzi reports {len(same)} unchanged images out of {len(sizes)} stored in the kit."
                    if evidence else "Roborazzi verification results are pending.")
    emit(verification + " The inventory excludes the separate screenshot-helper module.\n")
    if "KitShotsTest" in docs:
        output = docs["KitShotsTest"].findtext("system-out", "")
        measured = sorted((int(a), int(b)) for a, b in re.findall(r"(\d+) goldens, (\d+) bytes", output))
        counted = sorted((len(xs), sum(sizes[n] for _, n in xs)) for xs in (matrix, movement))
        if counted != measured:
            warn("KitShotsTest output and the stored matrix or strip totals differ.")
    audit["snapshots"] = dict(stats=stats, files=sizes, oversize=oversize, unchanged=len(same),
                              status={n: sorted(v) for n, v in evidence.items()})


def contrast(docs):
    palette = read(tokens / "Colors.kt")
    test = read(src / "test/kotlin/studio/ui/kit/ColorsTest.kt")
    def variables(name):
        section = re.search(rf"val {name}\s*=\s*listOf\(([^)]+)\)", test)
        return re.findall(r"\b\w+\b", section.group(1))
    pairs = [(f, b) for f in variables("text") for b in variables("backgrounds")]
    pairs += [pair for pair in re.findall(r"add\((\w+) to (\w+)\)", test) if pair != ("role", "background")]
    def luminance(argb):
        if (argb >> 24) != 255:
            raise ValueError("Transparent text pair requires a compositing audit")
        channels = [((argb >> shift) & 255) / 255 for shift in (16, 8, 0)]
        linear = [c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4 for c in channels]
        return sum(w * c for w, c in zip((.2126, .7152, .0722), linear))
    xml_results = []
    if "ColorsTest" in docs:
        output = docs["ColorsTest"].findtext("system-out", "")
        xml_results = re.findall(r"(\d+) text pairs, minimum contrast ([\d.]+)", output)
    if len(xml_results) != 2:
        warn("ColorsTest did not provide two measured palette minima.")
    emit("## Contrast\n")
    emit("| Palette | Text pairs | Weakest pair | WCAG ratio | JVM minimum |\n| --- | ---: | --- | ---: | ---: |")
    results = {}
    for index, theme in enumerate(("Dark", "Light")):
        block = re.search(rf"private object {theme}Ink\s*\{{([^}}]+)\}}", palette).group(1)
        ink = {k: int(v, 16) for k, v in re.findall(r"const val (\w+) = (0x[0-9a-fA-F]+)", block)}
        roles = {role: ink[color] for role, color in re.findall(rf"(\w+) = Color\({theme}Ink\.(\w+)\)", palette)}
        ratios = []
        for fg, bg in pairs:
            a, b = luminance(roles[fg]), luminance(roles[bg])
            ratios.append(((max(a, b) + .05) / (min(a, b) + .05), fg, bg))
        minimum, fg, bg = min(ratios)
        actual = xml_results[index][1] if len(xml_results) == 2 else None
        if actual and (int(xml_results[index][0]) != len(pairs) or abs(float(actual) - minimum) > .0005):
            warn(f"{theme} palette measurements disagree with ColorsTest.")
        if minimum < 4.5:
            warn(f"The {theme.lower()} palette has a contrast ratio below 4.5.")
        emit(f"| {theme} | {len(pairs)} | `{fg}` on `{bg}` | {minimum:.4f} | {actual or 'Pending'} |")
        results[theme] = dict(pairs=len(pairs), weakest=[fg, bg], calculated=minimum, jvm=actual)
    emit("\nThe WCAG column uses linearised sRGB luminance from the shipped palette values. "
         "Normal text requires 4.5 or higher for AA. The JVM column comes from ColorsTest.\n")
    audit["contrast"] = results


def compose():
    emit("## Compose compiler\n")
    logs = read(compose_log)
    input_file("compose_log", compose_log)
    rows = re.findall(r"Compose kit composables=(\d+) skippable=(\d+) unstable=(\d+)", logs)
    raw = [f for f in sorted(compose_dir.rglob("*-composables.txt"))
           if not re.search(r"(?:UnitTest|AndroidTest)", str(f), re.I)]
    sources = "\n".join(read(f) for branch in ("main", "debug", "hub") for f in (src / branch).rglob("*.kt"))
    entries = []
    for file in raw:
        input_file("compose/" + str(file.relative_to(compose_dir)), file)
        text = read(file)
        functions = list(re.finditer(r"^([^\n]*?\bfun\s+)([\w.<>-]+)\(", text, re.M))
        for i, match in enumerate(functions):
            flags, name = match.groups()
            if "UnstableProbe" in name or "ShotsTest." in name:
                warn("The supplied Compose report contains a probe or unit-test code.")
            symbol = re.escape(name.rsplit(".", 1)[-1])
            if re.search(rf"\bprivate fun (?:[\w.<>]+\.)?{symbol}\s*\(", sources) and not re.search(
                    rf"^\s*(?:public |internal )?fun (?:[\w.<>]+\.)?{symbol}\s*\(", sources, re.M):
                continue
            end = functions[i + 1].start() if i + 1 < len(functions) else len(text)
            params = re.findall(r"^[ \t]+(?:unused +)?(?:(?:unstable|runtime|uncertain) +)?([\w$<>-]+) *:",
                                text[match.end():end], re.M)
            entries.append((name, "skippable" in flags, params))
    calculated = (len(entries), sum(x[1] for x in entries), sum(len(x[2]) for x in entries))
    counts = tuple(map(int, rows[-1])) if rows else calculated
    if rows and entries and counts != calculated:
        warn("The Gradle Compose summary and compiler files disagree.")
    if not rows:
        warn("No Gradle Compose summary for the kit is available.")
    if not entries:
        warn("No usable production Compose compiler report was found.")
    if counts[2] or not counts[0] or "composeReportCheck FAILED" in logs:
        warn("Compose verification requires review.")
    allowed = {x.split(" | ", 1)[0].strip() for x in read(root / "config/compose-allow.txt").splitlines()
               if x.startswith("kit.") and " | " in x}
    exceptions = {"kit." + name for name, skippable, _ in entries if not skippable}
    if exceptions - allowed:
        warn("The production report includes non-skippable composables without a documented exception.")
    if counts[0]:
        emit(f"The compiler reported {counts[0]} public or internal composables, {counts[1]} skippable "
             f"and {counts[2]} unstable parameters. {len(exceptions & allowed)} non-skippable names "
             "match documented exceptions in `config/compose-allow.txt`.\n")
    else:
        emit("The compiler summary is pending.\n")
    audit["compose"] = dict(log=rows[-1] if rows else None, inferred=calculated, exceptions=sorted(exceptions))


def dependencies():
    emit("## Release artifact and dependencies\n")
    if input_file("release_aar", aar):
        size = aar.stat().st_size
        found = []
        def inspect(archive, prefix=""):
            for entry in archive.infolist():
                if entry.is_dir():
                    continue
                name = entry.filename.lower()
                if name.endswith(".jar") and not prefix:
                    with zipfile.ZipFile(io.BytesIO(archive.read(entry))) as child:
                        inspect(child, entry.filename + "/")
                    continue
                if re.search(r"\.(?:ttf|otf|woff2?|ttc|eot|fnt|bmp|png|jpe?g|webp|gif|heic|avif|tiff?|ico)$", name):
                    found.append(prefix + entry.filename)
                elif re.search(r"(?:^|/)res/font(?:-\w+)?/", name):
                    found.append(prefix + entry.filename)
        with zipfile.ZipFile(aar) as archive:
            inspect(archive)
        if found:
            warn("The release AAR contains bundled fonts or raster assets.")
        audit["release_aar"] = dict(bytes=size, fonts_and_bitmaps=found)
        emit(f"`{aar.name}` occupies **{size:,} bytes**. The AAR and embedded JARs contain "
             f"{len(found)} font or raster asset entries.\n")
    else:
        warn("The release AAR is unavailable.")
        emit("The release AAR measurement is pending.\n")
    input_file("module_graph", graph)
    direct = sorted({pair[1] for row in read(graph).splitlines()
                     if len(pair := row.split()) >= 2 and pair[0] == ":ui:kit"})
    if not direct:
        warn("No generated production dependency inventory for the kit was found.")
    if set(x for x in direct if x.startswith(":")) != {":kernel", ":script:model"}:
        warn("The kit's direct project dependencies differ from the expected module graph.")
    def material(coord):
        return coord.startswith(("androidx.compose.material", "com.google.android.material:",
                                 "org.jetbrains.compose.material", "androidx.wear.compose:compose-material"))
    direct_material = sorted(filter(material, direct))
    if direct_material:
        warn("The direct production graph contains a Material dependency.")
    emit(f"The module graph lists {len(direct)} direct production dependencies, "
         f"including {len(direct_material)} Material artifacts.\n")
    for coord in direct:
        emit(f"- `{coord}`")
    emit("")
    input_file("runtime_classpath", runtime_log)
    text = read(runtime_log)
    release = re.search(r"^releaseRuntimeClasspath(?:\s+-[^\n]*)?\n([\s\S]*?)(?:\n\s*\n|\Z)", text, re.M)
    deps = set()
    if release:
        for line in release.group(1).splitlines():
            if "(c)" in line:
                continue
            target = re.search(r"(?:\+|\\)---\s+([\w.-]+:[\w.-]+)", line)
            if target:
                deps.add(target.group(1))
    if not deps or not release or "FAILED" in release.group(1):
        warn("The resolved release runtime dependency report is missing or incomplete.")
        emit("The transitive release runtime check is pending.\n")
    else:
        forbidden = sorted(filter(material, deps))
        if forbidden:
            warn("Material is present on the release runtime classpath.")
        emit(f"The release runtime graph has {len(deps)} distinct requested external coordinates "
             f"and {len(forbidden)} Material matches. Constraints are excluded.\n")
    audit["dependencies"] = dict(direct=direct, runtime=sorted(deps),
                                 material=sorted(filter(material, set(direct) | deps)))


def finish():
    log = read(args.gate_log)
    input_file("gate_log", args.gate_log)
    gate = all(re.search(pattern, log, re.M) for pattern in (
        r"^> Task :gate(?:\s|$)", r"^> Task :ui:kit:verifyShots(?:\s|$)",
        r"^> Task :composeReportCheck(?:\s|$)", r"^BUILD SUCCESSFUL"))
    if not gate:
        warn("No successful full gate with verifyShots and composeReportCheck was supplied.")
    emit("## Release checks\n")
    if issues:
        emit("The following checks still need evidence or review.\n")
        for issue in issues:
            emit("- " + issue)
    else:
        emit("The full build gate passed, including screenshot verification and the Compose compiler check.")
    emit("\n## Device review\n")
    emit("Pending device review. Open the debug gallery on a phone and switch between the default "
         "look and Tareekh’s profile. Record the owner’s one-sentence verdict on whether it feels like a real phone.\n")
    audit.update(issues=issues, gate=gate, root=str(root))
    args.output.write_text("\n".join(report), encoding="utf-8")
    args.audit_json.write_text(json.dumps(audit, sort_keys=True, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {args.output} and {args.audit_json}")
    print(f"Outstanding checks {len(issues)}")
    if issues and args.strict:
        sys.exit(2)


emit("# Phase 12 · Phone interface kit\n")
gallery = inventory()
suites = junit()
snapshot_inventory(gallery, suites)
contrast(suites)
compose()
dependencies()
finish()

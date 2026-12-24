#!/usr/bin/env python3
"""Check generated app manifests or APKs. Run with the build variant and one or more paths."""
import argparse
import os
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID = "{http://schemas.android.com/apk/res/android}"
REQUIRED = {
    "orientation": 0x80, "screenSize": 0x400, "screenLayout": 0x100,
    "smallestScreenSize": 0x800, "keyboard": 0x10, "keyboardHidden": 0x20,
    "uiMode": 0x200, "density": 0x1000,
}
FORBIDDEN = {"activity-alias", "receiver", "provider", "service", "instrumentation"}


def read(path):
    if path.suffix.lower() != ".apk":
        return ET.parse(path).getroot()
    local = Path(__file__).resolve().parents[2] / "tools/cmdline-tools/bin/apkanalyzer"
    analyzer = os.getenv("APKANALYZER") or shutil.which("apkanalyzer") or str(local)
    env = dict(os.environ, APKANALYZER_OPTS="-Xmx192m -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1")
    xml = subprocess.check_output([analyzer, "manifest", "print", str(path)], env=env)
    return ET.fromstring(xml)


def inspect(root, variant, saves=False):
    errors = []
    def expect(condition, complaint):
        if not condition:
            errors.append(complaint)

    expect(root.tag == "manifest" and root.get("package"), "not a generated manifest")
    forbidden = [e.tag for e in root.iter() if e.tag in FORBIDDEN]
    expect(not forbidden, "forbidden entry points " + ", ".join(forbidden))
    permissions = [e.tag for e in root.iter() if e.tag.startswith(("permission", "uses-permission")) or ANDROID + "permission" in e.attrib]
    expect(not permissions, "permission declarations or requests present")
    expect(not any("androidx.startup" in value for e in root.iter() for value in e.attrib.values()), "AndroidX Startup entry present")
    expect(len(root.findall("application")) == 1, "expected one application")
    app = root.find("application")
    if app is None:
        return errors
    name = "studio.app.StudioDebugApp" if variant == "debug" else "studio.app.StudioApp"
    expect(app.get(ANDROID + "name") == name, "unexpected application class")
    if saves:
        expect(app.get(ANDROID + "allowBackup") == "true", "expected save backup")
        expect(app.get(ANDROID + "backupAgent") == "studio.app.SaveBackupAgent", "missing selective backup agent")
        expect(app.get(ANDROID + "fullBackupOnly") == "true", "full backup policy missing")
        expect(all(app.get(ANDROID + x) for x in ("dataExtractionRules", "fullBackupContent")), "missing backup XML")
    else:
        expect(app.get(ANDROID + "allowBackup") == "false", "backup enabled")
    if variant != "debug":
        expect(app.get(ANDROID + "debuggable", "false") == "false", "debuggable packaged app")
    expect(len(app.findall("activity")) == 1, "expected one activity")
    activity = app.find("activity")
    if activity is None:
        return errors
    expect(activity.get(ANDROID + "name") == "studio.app.StudioActivity", "unexpected launcher class")
    expect(activity.get(ANDROID + "enabled", "true") == "true", "launcher disabled")
    expect([e for e in app.iter() if e.get(ANDROID + "exported") == "true"] == [activity], "unexpected exported component")
    expect(activity.get(ANDROID + "resizeableActivity") == "true", "launcher is not resizeable")
    changes = activity.get(ANDROID + "configChanges", "")
    try:
        valid = int(changes, 0) & sum(REQUIRED.values()) == sum(REQUIRED.values())
    except ValueError:
        valid = REQUIRED.keys() <= set(changes.split("|"))
    expect(valid, "missing configuration handling")
    filters = app.findall(".//intent-filter")
    expect(len(filters) == 1 and filters == activity.findall("intent-filter"), "expected exactly one launcher filter")
    if filters:
        children = [(e.tag, e.get(ANDROID + "name")) for e in filters[0]]
        expected = [("action", "android.intent.action.MAIN"), ("category", "android.intent.category.LAUNCHER")]
        expect(sorted(children) == expected, "unexpected actions, categories or deep-link data")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--saves", action="store_true", help="require the recovered selective backup agent and XML")
    parser.add_argument("variant", choices=("debug", "benchmark", "release"))
    parser.add_argument("paths", type=Path, nargs="+")
    args = parser.parse_args()
    failed = False
    for path in args.paths:
        try:
            errors = inspect(read(path), args.variant, args.saves)
        except (ET.ParseError, OSError, subprocess.CalledProcessError) as exc:
            errors = [str(exc)]
        if errors:
            failed = True
            print(f"FAIL {path} " + " / ".join(errors), file=sys.stderr)
        else:
            print(f"PASS {path} one exported launcher, zero permissions and zero other entry points")
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())

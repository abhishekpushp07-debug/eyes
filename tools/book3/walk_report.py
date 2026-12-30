"""Says in plain sentences what a walk has shown. Called by walk.sh."""
import glob
import re
import sys
import xml.etree.ElementTree as tree


def read(folder):
    """The walks of the last run: name, seconds, what stopped it, what was found on the way."""
    walks = []
    for path in sorted(glob.glob(f"{folder}/*OrderedWalkTest*.xml")):
        root = tree.parse(path).getroot()
        said = root.findtext("system-out") or ""
        findings = sorted(set(re.findall(r"^finding=(.*)$", said, re.M)))
        for case in root.iter("testcase"):
            if case.find("skipped") is not None:
                continue
            stop = case.find("failure")
            if stop is None:
                stop = case.find("error")
            name = re.sub(r"^.*\[(.*)\]$", r"\1", case.get("name"))
            text = None if stop is None else (stop.text or stop.get("message") or "").split("\n\tat")[0]
            walks.append((name, float(case.get("time")), text))
        return walks, findings
    return walks, []


def report(title, roads, robot, folder, film):
    walks, findings = read(folder)
    lines, open_points = [], 0
    if robot != 0:
        open_points += 1
        lines.append("The robot of the engine is red or did not run: build/walk-robot.txt")
    if not walks:
        open_points += 1
        lines.append("Nothing was walked on the glass: build/walk-glass.txt")
    for name, seconds, stop in walks:
        lines.append(f"{'ends as the engine does' if stop is None else 'STOPPED'} · {name} · {seconds:.0f} s")
        if stop is not None:
            open_points += 1
            lines.append(f"  {stop.split('Parting: ')[-1].strip()}")
            lines.append("  the glass at that moment stands on the page")
    open_points += len(findings)
    lines += [f"found · {line}" for line in findings]
    lines.append("not run: a real phone, sound, real time" + ("" if film else ", pictures of every stop (--film)"))
    ended = sum(stop is None for _, _, stop in walks)
    if walks:
        lines.append("page: app/build/walk/page.html")
    lines.append(f"{title} · {roads} · {ended} of {len(walks)} walks ended · {len(findings)} findings · {open_points} open")
    return lines, open_points


if __name__ == "__main__":
    said, left = report(sys.argv[1], sys.argv[2], int(sys.argv[3]), sys.argv[4], len(sys.argv) > 5 and sys.argv[5])
    print("\n".join(said))
    sys.exit(1 if left else 0)

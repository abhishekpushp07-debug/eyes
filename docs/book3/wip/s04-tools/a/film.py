"""The ten of three.py that stood, then x16, then x22: one compile for all three. The place of x16's first is 10, that of x22's first 99."""
from pathlib import Path
TOOLS = Path("docs/book3/wip/s04-tools").resolve()
HOME, P = "studio/surfaces/film", "studio.surfaces."
plans = [{} for _ in range(3)]
for got, name in zip(plans, ("three.py", "a/x16.py", "a/x22.py")):
    exec((TOOLS / name).read_text(), got)
three, x16, x22 = plans
STOOD = (57, 61, 62, 63, 65, 67, 70, 71, 77, 91)
NEW = [P + x for x in ("StripFingerTest", "StripSpokenTest", "FilmNearTest", "FilmStripTest", "FilmPageTest")]
names, FILES, TESTS, CUTS = {}, {}, {}, []
for plan, cuts in ((three, [three["CUTS"][n] for n in STOOD]), (x16, x16["CUTS"]), (x22, x22["CUTS"])):
    for name, short, old, new in cuts:
        path = plan["FILES"][short]
        key = names.setdefault(path, path.rsplit("/", 1)[1][:-3])
        FILES[key] = path
        for test in NEW if plan is three else plan["TESTS"][short]:
            TESTS.setdefault(key, [])
            if test not in TESTS[key]:
                TESTS[key].append(test)
        CUTS.append((name, key, old, new))

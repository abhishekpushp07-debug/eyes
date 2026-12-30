import sys; from pathlib import Path
T=Path(sys.argv[1])/"tools/book3"
B={
"season_reports.py":('    if report["engine"] != engine:\n','    if False:\n'),                                       # .02 an old engine still counts
"season_debt.py":('(*name, day, "", title)','(*name, "", "", title)'),                                              # .04 no first day
"screens.py":('if ceiling and memory > ceiling:','if False:'),                                                        # .05 a screen above the 3D viewer
"endings.py":('"note": re.compile("[0-9]{1,4}").fullmatch,','"note": str,'),                                         # .13 free text in the sheet
"season_gate.py":('        elif (number > limit) if ceiling else (number < limit):','        elif ceiling and number > limit:'), # .16 too few seasons pass
"season_report.py":('for word in (WAITING, FAILED, PASSED)}','for word in (PASSED, FAILED, WAITING)}') ,             # placeholder
"handoff.py":('    return {key: marks.get(key, FREE) for key in known}, faults','    return marks, faults'),            # .20 a pocket nobody began is not counted
}
B["season_report.py"]=('    if by_word[WAITING]:\n        text += ["## Waits, and for whom", ""]','    if False:\n        text += ["## Waits, and for whom", ""]') # .17 nobody reads what waits
for f,(a,b) in B.items():
    p=T/f; t=p.read_text(); assert t.count(a)==1,(f,t.count(a)); p.write_text(t.replace(a,b))

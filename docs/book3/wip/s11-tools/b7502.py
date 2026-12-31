import sys; sys.path.insert(0,'/tmp/claude-0/s/504804402993/scratchpad/me'); from pybrk import go
R='season_reports.py'; D='season_debt.py'
go([
('02a a half look passes (as it was)',R,'if name in OF_FILES and report["seen"] != files:','if False:'),
('02b more files than the build has pass',R,'if name in OF_FILES and report["seen"] != files:','if name in OF_FILES and report["seen"] < files:'),
('02c only missing is asked',R,'OF_FILES = ("missing", "media")','OF_FILES = ("missing",)'),
('02d a half look that found a fault only waits',R,'return Claim(FAILED if reasons else WAITING, (*reasons, f"{name}: has seen','return Claim(WAITING, (*reasons, f"{name}: has seen'),
('02e the command forgets the number of files',R,'judge(name, text_of(name), *build[:3], build.files)','judge(name, text_of(name), *build[:3], 1)'),
('02f a half look hands its numbers out',R,'f"{name}: has seen {report[\'seen\']} of {files} files"))','f"{name}: has seen {report[\'seen\']} of {files} files"), report)'),
('02g a report under another name passes',R,'if report["report"] != name:','if False:'),
('02h episodes: more than there are pass',R,'claim.report["seen"] == number or more and claim.report["seen"] > number','claim.report["seen"] >= number'),
('04a a claim that waits pays all the same',D,'if claim.word == reports.WAITING or claim.report is None:','if claim.report is None:'),
('04b the list may lie in the repository',D,'    if public(out):','    if False:'),
('04c the command ends well though it waits',D,'return 0 if claim.report and claim.word != reports.WAITING else 2','return 0'),
('04d it does not say what is missing',D,'return claim.reasons[-1]','return "waits"'),
],['season_reports','season_debt','season_gate','season_limits','season_report'])

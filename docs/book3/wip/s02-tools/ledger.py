# ledger.py: rows of s02.csv, with the numbers read from the results of the last run
import csv,glob,re,sys
from pathlib import Path
def count(name):
    for r in sys.argv[1:] or ['.']:
        for f in glob.glob(f'{r}/**/build/test-results/**/TEST-*.{name}.xml',recursive=True):
            h=re.search(r'<testsuite [^>]*',Path(f).read_text()).group(0)
            n=lambda k:int(re.search(rf'{k}="(\d+)"',h).group(1))
            return f"{name} {n('tests')-n('failures')-n('errors')}/{n('tests')}"
    return f'{name} NOT RUN'
rows=[
('P52.01','done','c488b2eea',['StoryTableTest','StoryTableDamageTest'],'read by a second agent, faults repaired'),
('P52.02','built','414e177f4',['TargetFormsTest','TargetWorldTest','GivenNumberTest','GivenAnswerTest','GivenAfterUpdateTest','WrappedMessageTest','RobotTargetsTest','MessageTargetTest','VisibleToolOptionsTest'],'S02/2 to 5 and 16 to 18 are mended in 414e177f4 and 2656e6998, decision 54 is being checked; waits for its reader'),
('P52.03','done','c390d3cd0',['ToolKindsTest'],'read by a second agent; Android readers compile'),
('P52.04','done','46287bdd5',['TareekhE1VirtualPlayTest'],'seven splits, read line by line by a second agent: pure moves; Android compiles; Selectors.kt stands 30 lines under the limit, not 60'),
('P52.05','done','0ca003411',['PhonesTableTest','PhonesTest','PhonesAfterReloadTest'],'a second agent broke two rules, both seen; a finished episode lost its phone, repaired in 41a57b78a'),
('P52.06','built','414e177f4',['SavedPlayerTest','HistoricalSaveTest','SessionLeaseTest','AcceptedOnceTest','PinPartTest','LaidPapersTest','AfterTheEndSaveTest'],'format 3 is a draft until the reader is through (decision 52): S02/1, 2 and 4 are mended in 414e177f4'),
('P52.07','done','41a57b78a',['SessionStoryIndexTest','PhonesAfterReloadTest'],'repaired after a reload; a second agent broke two rules, both seen'),
('P52.08','done','1c4f472d3',['SilentPillTest'],'read by a second agent, faults repaired'),
('P52.09','built','53dbbae16',['PhoneScriptTest','PhoneFaultsTest'],'the audit found S02/15 open; in work. The packs of the three titles are byte for byte as before'),
('P52.10','built','53dbbae16',['PhoneScriptTest','PhoneFaultsTest'],'the audit found S02/13 and 14 open; in work'),
('P52.11','built','53dbbae16',['PhoneScriptTest','PhoneFaultsTest'],'the audit found S02/6 to 9 open; in work'),
('P52.12','built','5d81175d0',['SameMessagesTest','PhoneFaultsTest'],'the audit found S02/10 to 12 open; in work'),
('P52.13','built','8bf937396',['MeanwhileTest','HandOverStopTest'],'stands on P52.12, which is mended now (decision 65). a second agent broke five rules besides the builder, all seen'),
('P52.15','built','71a7cbce3',['PhoneOrdersTest'],'stands on P52.13 (decision 65). a second agent broke four rules; two were not seen and got their tests; 10,000 seasons once by hand, 0 stuck'),
]
with open('docs/book3/ledger/s02.csv','w',newline='') as f:
    w=csv.writer(f,lineterminator='\n'); w.writerow('id,status,commit,date,checks,notes'.split(','))
    for i,s,c,t,n in rows: w.writerow([i,s,c,'2026-12-29','; '.join(map(count,t)),n])
print(Path('docs/book3/ledger/s02.csv').read_text())

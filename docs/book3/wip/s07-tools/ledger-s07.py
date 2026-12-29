import csv
D='2026-12-29'
L='the lead broke one rule and its named test turned red, restored it is green'
rows=[
('P59.01', 'done', '2b2a5b243+182e5ba1b+3ed797456+eadf8aea4+4eee2a378', '[JVM] PaperTableTest 11 of 11, WordsTest 6 of 6', 'confirmed by AUDIT-2; its small find S07/19 is mended: every limit has its test; a picture table since decision 60; API model'),
('P59.04', 'done', '19af75028+ac3cd9f6a+b63a89c10+fc0ce171c', '[JVM] PapersTest', 'AUDIT-2: deserves done once the two classes of one name are apart, mended in ac3cd9f6a; S07/20 mended; a fit waits for one right piece; API engine; break check: 10 rules broken, one had no test (a folded envelope offered to itself), it has one now, 10 red'),
('P59.05', 'done', '2110583c5+525962783', '[JVM] PaperTargetsTest', 'its line in VisibleToolOptions is in; the lead broke nine rules, each turned a test red, restored they are green'),
('P59.07', 'done', '2578841b9+b5fa76e7d', '[TOOL] test_hand.py 7 of 7', 'confirmed by AUDIT-2; a line that runs off the sheet is refused now'),
('P59.08', 'built', '2578841b9+adaf5031e+897e3c934', '[TOOL] test_relief.py 9 of 9', 'confirmed by AUDIT-2; a dent that only its neighbours show is refused now; waits for the phone of P59.09'),
('P59.09', 'pending-device', '4a2c1b541+6164adeaf+71521b736+897e3c934', '[JVM] ReliefTest, FxRegistryTest, FxSafetyTest on Android 37; [SIM] shader in Skia, part of test_relief.py', 'confirmed by AUDIT-2; S07/16 mended: a dent in one height shows under its own lamp alone; [DEV] GPU time on the weak phone open'),
('P59.11', 'done', '2578841b9+0549736b3', '[JVM] LampStateTest 5 of 5, LampHandsTest with real fingers on Android 37', 'confirmed by AUDIT-2; S07/14 and 15 mended: for whoever hears the page the lamp stays where it was put'),
('P59.02', 'done', 'c575fa032+0f5118d3b+7819e6070+fc0ce171c', '[JVM] PaperRulesTest, PaperChecksTest, PaperRoadsTest, PaperGroundTest', 'confirmed by AUDIT-2; five gaps of our own check are closed; S07/18 mended, its test turns red when the rule is broken; break check 29 December: 7 rules broken, 7 red'),
('P59.03', 'done', '8b6a5e143+0f5118d3b+f88e2f84c+fc0ce171c+e0122c077', '[JVM] PaperGroundTest, PaperRulesTest', 'confirmed by AUDIT-2; S07/17 mended; the line of decision 63 is in with a test that is red without it; break check: 9 rules broken, 9 red'),
('P59.10', 'done', '9962285ce+84887e666', '[JVM] PairStripTest on Android 37; [SHOT] 6 pictures', 'the lead broke one rule and its named test turned red, restored it is green'),
('P59.18', 'built', 'b174ba331', '[JVM] LayerSurfaceTest 3 of 3, EmptySheetTest 1 of 1 on Android 37; [SHOT] 5 pictures', 'the lead broke one rule and its named test turned red, restored it is green; waits for P59.13'),
('P59.22', 'built', 'fcabc28a6+09cd1f375+ee547d305', '[JVM] LiftedPaperTest 2 of 2 on Android 37, LiftFromReaderTest in the patch for S06; [SHOT] 2 pictures looked at', 'no second agent yet: AUDIT-2; the word in the reader waits for S06'),
('P59.12', 'done', '6aa60a786+2795adbc6+366d355dd', '[JVM] HeldTiltTest 8 of 8, HeldTiltListenerTest 2 of 2 on Android 37', 'the lead let the listener live on and every test stayed green: HeldTiltListenerTest was missing, it turns red now; W2 added the turned screen, four rotations; how it feels in a hand needs a phone'),
('P59.15', 'built', 'a77b44564+990b5d056+f19086375', '[JVM] MachineTextTest 7 of 7, TypedSheetTest 3 of 3 on Android 37; [SHOT] four machines and a Hindi page', 'S07/5, 6, 8, 21 mended, each test red first; the picture showed that a paragraph broke the gap of its machine, mended'),
('P59.16', 'built', 'c6106ed59+990b5d056+f19086375', '[JVM] MachineSurfaceTest 3 of 3 on Android 37; [SHOT] 7 pictures looked at, three habits kept', 'S07/7, 8, 21 mended; waits for P59.14'),
('P59.17', 'built', '6164adeaf+71521b736+6bd00e727', '[JVM] LightSurfaceTest, DentTouchTest on Android 37; [SHOT] 9 pictures', 'a dent is touched from where it is seen; S07/9 mended: every still is held against the shader at the same stop; waits for P59.09'),
('P59.19', 'built', 'f06957929+b9b0b8828', '[JVM] TornPoseTest 7 of 7, TornHandsTest 8 of 8 with real fingers on Android 37; [SHOT] 13 pictures looked at', 'S07/2, 10, 12 mended, each test red first; also found: a crash with deep teeth and a steep turn, a gap when the lower piece is held; waits for P59.13'),
('P59.20', 'built', 'f06957929+fae2d2cb7+eadf8aea4+9dda8ddc3+baac72a3b+70f179650', '[JVM] FoldPoseTest, FoldSurfaceTest, PaperTrayTest on Android 37; [SHOT] 13 pictures looked at', 'S07/3, 11, 12 mended; the papers of a tray share one scale; waits for P59.19'),
('P59.21', 'built', 'c6106ed59+fae2d2cb7+839b9804b+c48ac2167+7b1104aa2+HEAD12', '[JVM] BarSurfaceTest, BarRulerTest on Android 37; [SHOT] 9 pictures looked at', 'S07/4 and 13 mended: whole letters in Hindi, a bar over two rows; waits for P59.13 and P59.15'),
('P59.13', 'built', 'f5ea961fe+a52d770bc+eadf8aea4+bde9792d8', '[JVM] CompareFormsTest 2 of 2, all present compare tests green on Android 37', 'W2 broke one rule and the tests stayed green: the missing test is written and turns red now; the compiler learns the six forms with P59.06'),
('P59.14', 'built', 'b48f5da0e+84887e666', '[JVM] HandSurfaceTest, InkFitTest, PaperReaderTest on Android 37; [SHOT] 6 pictures looked at', 'no second agent yet: AUDIT-2; waits for P59.05 and P59.13'),
('P59.23', 'built', 'b96c832e3+3ed797456+f14e4cd16+eadf8aea4+8428f3ebb', '[JVM] PaperWordsTest 2 of 2, PaperReaderTest: six forms by screen reader, the coach silent, on Android 37', 'waits for P59.14 to P59.22'),
('P59.06', 'built', '64fa51bfb', '[SIM] PaperTitleTest 4 of 4, compileTitles, simTitles', 'every road ends, also the one that is wrong every time; the walk P59.24 is its second look'),
]
import sys
h=sys.argv[1]
with open('docs/book3/ledger/s07.csv','w',newline='') as f:
    w=csv.writer(f,lineterminator='\n'); w.writerow('id,status,commit,date,checks,notes'.split(','))
    for i,s,c,k,n in sorted(rows): w.writerow([i,s,c.replace('HEAD12',h),D,k,n])

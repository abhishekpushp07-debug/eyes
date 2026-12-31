P='surfaces/src/main/kotlin/studio/surfaces/paper/'
BASE={k:P+k+'.kt' for k in ('FoldPose','FoldTable','FoldStage','FoldSurface','FoldDrawing','PaperDesk')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.Fold*','--tests','*.paper.PaperReaderTest','--tests','*.paper.PaperShotsTest','--tests','*.paper.PaperTrayTest']
G=[
('F1',T,[
 ('FoldPose','a packet is never laid on its side','whatGoesInIsWhatTheEnvelopeHolds','listOf(false, true).map { lying ->','listOf(false).map { lying ->'),
 ('FoldPose','the inner crease throws first','theMiddleStaysOnTheTableAndTheRestTurnsOverIt','turned.filter { it > MIDDLE && it < line }.asReversed()','turned.filter { it > MIDDLE && it < line }'),
 ('FoldPose','of two creases on each other the inner one opens','aFingerMeansTheNearestCreaseAndTheOuterOneOfTwo','{ crease -> -abs(at(crease) - MIDDLE) }','{ crease -> abs(at(crease) - MIDDLE) }'),
 ('FoldTable','a packet is folded again inside its envelope','aPacketComesOutBeforeItIsFoldedAgain','        slide.snapTo(OUT)\n        pose = pose.tap(crease)','        pose = pose.tap(crease)'),
 ('FoldTable','that it was pushed in is not saved','whatWasFoldedIsStillFoldedWhenTheAppComesBack','pushed = true in kept)','pushed = false)'),
 ('FoldTable','a lifted packet hangs in the air','aPacketThatNeverReachedTheMouthGoesBack','if (pushed < AIR && !stopped) slide','if (pushed > AIR && !stopped) slide'),
 ('FoldTable','a hand pushes it through the bottom','aHandCannotPushItThroughTheEnvelope','(pushed + by).coerceIn(OUT, stop())','(pushed + by).coerceAtLeast(OUT)'),
 ('FoldStage','a finger on a crease folds nothing','aFingerOnACreaseTurnsThatPanelAndTurnsItBack','hands.launch { table.fold(table.sheet.nearest(table.pose, at), time) }','hands.launch { table.sheet.nearest(table.pose, at) }'),
 ('FoldStage','a turned crease still offers to fold','aCreaseSaysWhetherItWillFoldOrOpen','if (crease in table.pose.turned) P59Words.UNFOLD else P59Words.FOLD','P59Words.FOLD'),
 ('FoldStage','with less motion it moves all the same','withoutMotionTheFoldIsThereAtOnce','if (Studio.reduceMotion) NOW else FOLD_MS','FOLD_MS'),
 ('FoldSurface','the letter is handed in instead of the envelope','aLetterIsFoldedAndPushedIntoBothEnvelopes','submit(Target.File(envelope.sheet.file))','submit(Target.File(question.held.file))'),
 ('FoldSurface','what the hands find is not told aloud','whetherItWentInIsToldWithoutBeingAskedFor','Modifier.semantics { liveRegion = LiveRegionMode.Polite }','Modifier'),
 ('FoldDrawing','the writing lies bright on the back','foldedForOneEnvelope','if (back) drawRect(paper, alpha = COVER)\n','if (!back) drawRect(paper, alpha = COVER)\n'),
 ('PaperDesk','the tray does not tell which one is chosen','theTrayTellsWhichEnvelopeLiesOnTheTable','.semantics { selected = here }','.semantics { selected = false }'),
]),
('F2',T,[
 ('FoldTable','the next envelope finds the packet pushed in','theNextEnvelopeIsTriedAnew','        slide.snapTo(OUT)\n        envelope = next','        envelope = next'),
 ('FoldTable','a panel jumps over','aPanelTakesItsTimeToTurnOver','if (crease in pose.turned) OVER else OPEN, tween(milliseconds))','if (crease in pose.turned) OVER else OPEN, tween(milliseconds / milliseconds.inc()))'),
 ('FoldStage','nothing takes time, on no phone','aPanelIsSeenOnItsWay','if (Studio.reduceMotion) NOW else FOLD_MS','if (Studio.reduceMotion) NOW else NOW'),
 ('FoldStage','the bottom is felt at every push','aFingerPushesThePacketInAndFeelsTheBottomOnce','if (moving && table.stopped)','if (table.stopped)'),
 ('FoldStage','a packet that goes in on its side is drawn upright','foldedBothWays','if (table.slot?.lying == true) QUARTER else NONE','if (table.slot?.lying == null) QUARTER else NONE'),
 ('FoldStage','the front of the envelope lies behind the letter','foldedForOneEnvelope','.drawBehind { front(paper, ink) }','.drawBehind { inside(paper, ink) }'),
 ('FoldSurface','the first line is not there','theTrayTellsWhichEnvelopeLiesOnTheTable','envelope == null -> BasicText(lex.text(P59Words.START_FOLD), style = body)','envelope == null -> Unit'),
 ('FoldSurface','which envelope lies there is forgotten','whatWasFoldedIsStillFoldedWhenTheAppComesBack','var chosen by rememberSaveable(key)','var chosen by remember(key)'),
 ('FoldSurface','too wide is said to stand out','aLetterIsFoldedAndPushedIntoBothEnvelopes','wide > NONE ->','wide < NONE ->'),
]),
]

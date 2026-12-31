"""What P59.13 to P59.17 promise, broken by a stranger. WRITTEN, NEVER RUN: not one group, and the new tests were never compiled.
Every string was counted once in ddc7d9581. Before the first run:
1. Copy brk-tests/{HandGrip,LampGrip,MachineBack}Test.kt.txt to surfaces/src/test/kotlin/studio/surfaces/paper/, CompareFingersTest to
   .../surfaces/compare/, BlackBarTest to ui/phone/src/test/kotlin/studio/ui/phone/paper/, each without its first line and without .txt.
2. HandFeelTest, LightTouchTest, MachineTouchTest and TypedMarksTest are of s07-now-small.patch: land that first (groups c, d and e name them).
3. Into CompareFormsTest: @Test fun aPaperFormWithoutItsPapersIsAnsweredOnTheCard() =
       PaperTable.FORMS.forEach { form -> assertTrue(form, CARD in asked(form) { session, card -> ComparePlugin(session, card) }) }
4. All of them green on the unbroken code, then: python3 docs/book3/wip/s07-tools/rungrp.py docs/book3/wip/s07-tools/w3-own-breaks.py a b c d e
A want of '?' has no test that I know of: "also red" tells whether one sees it. Stopped in the middle, rungrp.py leaves its breaks behind: git checkout."""
S='surfaces/src/main/kotlin/studio/surfaces/'; P=S+'paper/'; C=S+'compare/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE={k:C+k+'.kt' for k in ('ComparePlugin','CompareForms','CompareGestures')}
BASE|={k:P+k+'.kt' for k in ('PaperForms','PaperDesk','HandSurface','HandTable','SheetPose','SheetView','Flights','MachineSurface','HabitRows','LightSurface')}
BASE|={k:U+k+'.kt' for k in ('TypedLine','TypedSheet','TypedCut','MachineText','LampHands','LampView','LampState','LitSheet','TouchPlace')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*','--tests','*.Compar*']
Y=[':ui:phone:testDebugUnitTest','--tests','*.phone.paper.*',':apps:files:testDebugUnitTest','--tests','*.paper.*','--tests','*.doc.*','--tests','*Typed*','--tests','*Document*']+T
G=[
('a',T,[
 ('PaperForms','13 a paper tool without its papers is blank: he stands still for good','aPaperFormWithoutItsPapersIsAnsweredOnTheCard','        fallback.Surface(scene.request, scene.host)\n        return','        return'),
 ('CompareGestures','13 two fingers bring the wrong place closer','whatTheFingersBringCloserIsWhatTheyTouch','ImagePoint(centroid.x / size.width - CENTER, centroid.y / size.height - CENTER)','ImagePoint(ZERO_F, ZERO_F)'),
 ('SheetPose','14 the finger on a page made larger means another letter','onAPageMadeLargerTheLetterUnderTheFingerIsCutOut','val corner = at + Offset(','val corner = Offset('),
 ('HandSurface','14 the reader hears no look before he cuts','aLetterSaysHowItIsWrittenBeforeItIsCutOut','"look" to trait.look','"look" to ""'),
 ('Flights','14 a letter that goes back leaves its hole','aLetterThatGoesBackLeavesNoHole','        if (flights.now === flight) flights.now = null\n',''),
 ('MachineSurface','16 after Back nothing is pointed out','theHabitHeLookedAtIsStillPointedOutAfterBack','var shown by rememberSaveable(key)','var shown by remember(key)'),
 ('MachineSurface','16 the last lines of a page are out of reach','aFingerPushesThePagesUpToTheirLastLine','Modifier.weight(PAGES, fill = false).verticalScroll(rememberScrollState())','Modifier.weight(PAGES, fill = false)'),
 ('LampHands','17 a trembling finger draws the lamp and finds nothing','aFingerThatTremblesStillFindsTheMark','way.getDistance() > slop','way.getDistance() > 0f'),
 ('TouchPlace','17 the reader is not told which mark is chosen','theChosenMarkIsToldAsChosen','                selected = chosen\n',''),
 ('LampView','17 after Back the lamp hangs between two stills','aLampLeftBetweenTwoStillsComesBackAtAStop','        lamp.press()\n        lamp.release(motion)\n',''),
]),
('b',T,[
 ('PaperForms','13 a letter and its envelopes have no tool','aLetterIsFoldedAndPushedIntoBothEnvelopes','if (torn != null) tornSurface(torn) else folds?.let { foldSurface(it) }','if (torn != null) tornSurface(torn) else folds?.let { }'),
 ('CompareForms','13 a wrong verdict closes the tool','aVerdictThatNothingProvesLeavesTheMarksOnTheTable','        kit.session.routeAnswer(state, input, miss) { host.submit(it.target) }','        host.submit(input.target)'),
 ('CompareGestures','13 the enlarged picture cannot be pushed','whatTheFingersBringCloserIsWhatTheyTouch','pan.x / size.width, pan.y / size.height, center','0f * pan.x, 0f * pan.y, center'),
 ('SheetView','14 a hand that moves a page cuts letters','aHandThatMovesAPageCutsNothingOut','detectTapGestures { if (!ask(it)) scope.launch { ring.show(it) } }','detectTapGestures(onPress = { if (!ask(it)) scope.launch { ring.show(it) } })'),
 ('HandTable','14 after Back the strip is empty','theCutLettersStayWhereTheyWereLaid','rememberSaveable(key, saver = HandTable.saver(question)) { HandTable(question) }','androidx.compose.runtime.remember(key) { HandTable(question) }'),
 ('HabitRows','16 the row says of the first page what the second does','aPageOfOneRowHasNoGapToBeMeasured','listOf(first, second).map { if (it in bare)','listOf(second, first).map { if (it in bare)'),
 ('MachineSurface','16 the habits below the edge are out of reach','whoGoesOnComesToEveryHabit','Modifier.weight(FILL).verticalScroll(rememberScrollState())','Modifier.weight(FILL)'),
 ('LampHands','17 the finger that stays after a pinch throws the lamp','twoFingersMoveTheSheetAndNeverTheLamp','pinched = pinched || event','pinched = event'),
 ('LightSurface','17 after Back the mark is not chosen','theLampHangsWhereItHung','var chosen by rememberSaveable(key)','var chosen by androidx.compose.runtime.remember(key)'),
]),
('c',T,[
 ('ComparePlugin','13 a form that nobody draws leaves a blank tool','aFormThatNobodyDrawsIsAnsweredOnTheCard','            kit.fallback.Surface(request, host)\n','            if (view == null) kit.fallback.Surface(request, host)\n'),
 ('ComparePlugin','13 the table goes while the story shows no question','allSixFormsAreAnsweredInARowAndTheCoachStaysSilent','val state = now.takeIf { it.argumentView(request.interaction) != null } ?: last.value','val state = now'),
 ('SheetView','14 no ring where nothing was found','aTapOnNothingLeavesARingThatFadesAndCostsNothing','if (!ask(it)) scope.launch','if (!ask(it) && false) scope.launch'),
 ('PaperDesk','14 too little is shown and not told','theCutThatWaitsAndTooFewPairsAreToldWithoutBeingAskedFor','Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)\n    Row','Modifier, body)\n    Row'),
 ('MachineSurface','16 a touched habit is not pointed out','aTouchedHabitIsPointedOutOnBothPages','{ shown = row.id }','{ }'),
 ('HabitRows','16 the two cuts never lie on one another','aFingerOnAHabitLaysItsTwoCutsOnOneAnother','                over,\n                Modifier.clear','                false,\n                Modifier.clear'),
 ('LampHands','17 two fingers draw the lamp as well','twoFingersMoveTheSheetAndNeverTheLamp','if (pinched) pinch(event) else drag(event.calculatePan())','if (pinched) pinch(event)\n        drag(event.calculatePan())'),
 ('LampView','17 the page has no way to the stops for a reader','thePageItselfSendsTheLampToEveryStop','            STOPS.map { stop ->\n                CustomAccessibilityAction','            STOPS.take(1).map { stop ->\n                CustomAccessibilityAction'),
 ('LitSheet','17 the still of the right lies under the lamp on the left','theStillOfAStopIsWhatTheShaderShowsThere','seam(-lamp.at.x)','seam(lamp.at.x)'),
]),
('d',Y,[
 ('TypedLine','15 a covered word is silent','theEyeCountsTheParagraphsThatTheEarHears','if (bars.isEmpty()) return@remember Modifier','if (bars.size < 99) return@remember Modifier'),
 ('TypedLine','15 a black bar is not drawn','aBlackBarIsDrawnInEveryRowItRunsThrough','drawRect(ink, box.topLeft, box.size)','Unit'),
 ('TypedLine','15 what was searched is not marked','?','AnnotatedString(it.text, it.spanStyles + marks)','AnnotatedString(it.text, it.spanStyles)'),
]),
('e',Y,[
 ('TypedLine','15 a bar over two rows is drawn in the first alone','aBlackBarIsDrawnInEveryRowItRunsThrough','groupBy(::getLineForOffset).map { (line, letters) ->','groupBy(::getLineForOffset).entries.take(1).map { (line, letters) ->'),
 ('TypedSheet','15 an empty line is counted as a paragraph','theEyeCountsTheParagraphsThatTheEarHears','if (line.isNotBlank()) paragraph++','paragraph++'),
 ('TypedSheet','15 the page forgets its margin','?','maxWidth * habits.margin / WHOLE','maxWidth * 12 / WHOLE'),
 ('MachineText','15 a letter that prints pale is as black as the others','onlyTheDeclaredLetterCarriesTheHabit','PALE = 0.55f','PALE = 0.95f'),
]),
]

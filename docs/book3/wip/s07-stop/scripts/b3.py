"""B1's breaks. Run from the root of w2: python3 rungrp.py b1.py <groups>. '?' names no test yet: "also red" tells."""
S='surfaces/src/main/kotlin/studio/surfaces/'; P=S+'paper/'; C=S+'compare/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE={k:C+k+'.kt' for k in ('ComparePlugin','CompareForms','CompareGestures','ComparisonFrame','ComparisonRestore','CompareSurface','ComparisonPicker','DocPairView','ComparePickView','ReviewImage','CompareAnswer')}
BASE|={k:P+k+'.kt' for k in ('PaperForms','PaperDesk','HandSurface','HandTable','SheetPose','SheetView','Flights','MachineSurface','HabitRows','LightSurface')}
BASE|={k:U+k+'.kt' for k in ('Nearness','TypedLine','TypedSheet','TypedCut','MachineText','LampHands','LampView','LampState','LitSheet','TouchPlace','PaperSays')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*','--tests','*.Compar*','--tests','*.SharedFeedbackTest','--tests','*.DocPair*','--tests','*.ToolsTwo*','--tests','*.PickInventory*','--tests','*.EvidenceRows*','--tests','*.ArgumentSurfaceTest']
TA=T+[':ui:phone:testDebugUnitTest','--tests','*.phone.paper.*']
BASE|={'CompareSurface':C+'CompareSurface.kt','PluginWiring':'app/src/main/kotlin/studio/app/PluginWiring.kt','P59Wiring':'app/src/main/kotlin/studio/app/book3/P59Wiring.kt'}
AP=[':app:testDebugUnitTest','--tests','*PaperOnTheTableTest','--tests','*GreyParcelTest','--tests','*PaperFromFilesTest']
G=[
('g',[':apps:files:testDebugUnitTest','--tests','*Typed*','--tests','*Machine*']+AP+TA,[
 ('PluginWiring','13 in the app no typed page reaches a table','everyPaperIsAnsweredOnThePhoneAndTheParcelGetsItsSignature','                comparisonPages(at.owner, at.pack),','                { _, _ -> null },'),
 ('ComparePlugin','13 a form that nobody draws leaves a blank tool','aFormThatNobodyDrawsIsAnsweredOnTheCard','            kit.fallback.Surface(request, host)\n','            if (view == null) kit.fallback.Surface(request, host)\n'),
 ('PluginWiring','13 in the app the papers on a table are blank','aNoteOnTheTableShowsItsWriting','?.forComparison(at.title, at.pack) ?: { null },','?.forComparison(at.title, at.pack)?.takeIf { false } ?: { null },'),
 ('P59Wiring','17 in Files a lifted sheet has no pictures of the light','aLowLampBringsTheNumberOutOfThePad','if (pictures == null) return','if (pictures == null || true) return'),
 ('DocPairView','13 the details push both pages out','theAnswerOverTwoPagesIsWithinReachOnASmallPhone','max = this@BoxWithConstraints.maxHeight / SHARES','max = this@BoxWithConstraints.maxHeight / 1'),
 ('CompareForms','13 the later picture stands where the earlier one is named','theEarlierPictureLiesOnTheLeftOfTheEdge','ComparisonFrame(view, first, last)','ComparisonFrame(view, last, first)'),
 ('CompareForms','13 a miss is not told','aMissIsToldWithoutBeingAskedFor','BasicText(missed, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)','BasicText(missed, style = body)'),
 ('ComparisonRestore','13 the ring of one question lies on the next one','?','takeIf { question == saved[OWNER] }?.also','also'),
 ('ComparePickView','13 the page he takes is not the one he touched, or none','aChosenPageIsStillChosenAfterBack','{ if (pick(item)) onPicked() }','{ if (pick(candidates.first())) onPicked() }'),
 ('LampHands','17 two fingers draw the lamp as well','twoFingersMoveTheSheetAndNeverTheLamp','if (pinched) pinch(event) else drag(event.calculatePan())','if (pinched) pinch(event)\n        drag(event.calculatePan())'),
 ('LightSurface','17 under the lamp overhead the marks can be found with a finger','bothRoadsOfferTheSamePlacesAtTheSameStops','for (dent in shown) TouchPlace','for (dent in relief.dents) TouchPlace'),
 ('PaperSays','17 a smooth page says nothing at all','whoOnlyHearsThePageFindsWhatWasPressedIntoItAndEveryTouchBringsHimOn','if (dents.isEmpty()) lexicon.text(P59Words.SMOOTH) else','if (dents.isEmpty()) "" else'),
 ('LampView','17 nobody is told what the light brought up','?','.liveRegion(polite = true)',''),
 ('CompareSurface','13 after Back the edge of the two pictures is in the middle again','?','rememberSaveable(earlier, later, saver = Wipe.Saver) { Wipe() }','remember(earlier, later) { Wipe() }'),
 ('LampState','17 a place that is no number is taken for a lamp','?','it.size == PLACE && it.all(Float::isFinite)','it.size == PLACE'),
 ('SheetPose','14 the page that was brought closer is whole after Back','?','it.scale = scale.coerceIn(FITS, LARGEST)','it.scale = FITS'),
 ('HandSurface','14 he is told another reason why nothing was lifted','?','tell(if (spot == null) P59Words.LIFT_NOTHING else P59Words.LIFT_GONE, "")','tell(if (spot == null) P59Words.LIFT_GONE else P59Words.LIFT_NOTHING, "")'),
 ('TypedLine','15 a black bar is not drawn','aBlackBarIsDrawnInEveryRowItRunsThrough','drawRect(ink, box.topLeft, box.size)','drawRect(ink, box.topLeft, box.size * 0f)'),
 ('MachineText','15 after a full stop there is one space, whatever the machine does','theRoomAfterAFullStopIsWiderAndNoLetterIsAdded','val more = (habits?.afterStop ?: ONE) - ONE','val more = NONE'),
 ('TypedSheet','15 the page forgets its margin','theWritingBeginsWhereTheMarginOfItsMachineEnds','maxWidth * habits.margin / WHOLE','maxWidth * 12 / WHOLE'),
]),
]

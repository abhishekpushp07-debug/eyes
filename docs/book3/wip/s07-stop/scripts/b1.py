"""B1's breaks. Run from the root of w2: python3 rungrp.py b1.py <groups>. '?' names no test yet: "also red" tells."""
S='surfaces/src/main/kotlin/studio/surfaces/'; P=S+'paper/'; C=S+'compare/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE={k:C+k+'.kt' for k in ('ComparePlugin','CompareForms','CompareGestures','ComparisonFrame','ComparisonRestore','CompareSurface','ComparisonPicker','DocPairView','ComparePickView','ReviewImage','CompareAnswer')}
BASE|={k:P+k+'.kt' for k in ('PaperForms','PaperDesk','HandSurface','HandTable','SheetPose','SheetView','Flights','MachineSurface','HabitRows','LightSurface')}
BASE|={k:U+k+'.kt' for k in ('Nearness','TypedLine','TypedSheet','TypedCut','MachineText','LampHands','LampView','LampState','LitSheet','TouchPlace','PaperSays')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*','--tests','*.Compar*','--tests','*.SharedFeedbackTest','--tests','*.DocPair*','--tests','*.ToolsTwo*','--tests','*.PickInventory*','--tests','*.EvidenceRows*','--tests','*.ArgumentSurfaceTest']
TA=T+[':ui:phone:testDebugUnitTest','--tests','*.phone.paper.*']
BASE|={'PluginWiring':'app/src/main/kotlin/studio/app/PluginWiring.kt','P59Wiring':'app/src/main/kotlin/studio/app/book3/P59Wiring.kt'}
AP=[':app:testDebugUnitTest','--tests','*PaperOnTheTableTest','--tests','*GreyParcelTest','--tests','*PaperFromFilesTest']
G=[
('w1',[':apps:files:testDebugUnitTest','--tests','*MachineCountTest']+AP,[
 ('PluginWiring','13 in the app no typed page reaches a table','?','                comparisonPages(at.owner, at.pack),','                { _, _ -> null },'),
 ('P59Wiring','17 in the app the lamp does not follow the hand','theLampGoesWithThePhoneUntilHePutsThePaperDown','sensors?.let { handTilt(it, screen) }','sensors?.takeIf { false }?.let { handTilt(it, screen) }'),
]),
('w2',AP,[
 ('PluginWiring','13 in the app the papers on a table are blank','aNoteOnTheTableShowsItsWriting','?.forComparison(at.title, at.pack) ?: { null },','?.forComparison(at.title, at.pack)?.takeIf { false } ?: { null },'),
 ('P59Wiring','17 in Files a lifted sheet has no pictures of the light','aLowLampBringsTheNumberOutOfThePad','if (pictures == null) return','if (pictures == null || true) return'),
]),
('a',TA,[
 ('PaperForms','13 a paper tool without its papers is blank: he stands still for good','aPaperFormWithoutItsPapersIsAnsweredOnTheCard','        fallback.Surface(scene.request, scene.host)\n        return','        return'),
 ('CompareGestures','13 two fingers bring the wrong place closer','whatTheFingersBringCloserIsWhatTheyTouch','ImagePoint(centroid.x / size.width - CENTER, centroid.y / size.height - CENTER)','ImagePoint(ZERO_F, ZERO_F)'),
 ('ComparePlugin','13 the table goes while the story shows no question','allSixFormsAreAnsweredInARowAndTheCoachStaysSilent','?: last.value','?: now'),
 ('CompareForms','13 an answer that comes too late is given to the next question','aYesThatComesTooLateIsSaidToNobody','it.playback == state.playback && it.interaction?.index == request.interaction.index','it.playback == state.playback'),
 ('ComparisonRestore','13 after Back his ring is gone','theNewScreenShowsTheRingButStillRequiresConfirmation','if (point != null && other != null) frame.restore','if (point != null && other == true) frame.restore'),
 ('LampHands','17 a trembling finger draws the lamp and finds nothing','aFingerThatTremblesStillFindsTheMark','way.getDistance() > slop','way.getDistance() > 0f'),
 ('TouchPlace','17 the reader is not told which mark is chosen','theChosenMarkIsToldAsChosen','                selected = chosen\n',''),
 ('LampView','17 after Back the lamp hangs between two stills','aLampLeftBetweenTwoStillsComesBackAtAStop','        lamp.press()\n        lamp.release(motion)\n',''),
 ('LightSurface','17 a mark out of the light is still an answer','bothRoadsOfferTheSamePlacesAtTheSameStops','shown.firstOrNull { it.id == chosen }','relief.dents.firstOrNull { it.id == chosen }'),
]),
('b',[':apps:files:testDebugUnitTest','--tests','*MachineCountTest']+AP+TA,[
 ('ComparePlugin','13 the table goes while the story shows no question','theTableStandsUntilItIsPutAway','?: last.value','?: now'),
 ('PluginWiring','13 in the app no typed page reaches a table','?','                comparisonPages(at.owner, at.pack),','                { _, _ -> null },'),
 ('P59Wiring','17 in the app the lamp does not follow the hand','theLampGoesWithThePhoneUntilHePutsThePaperDown','sensors?.let { handTilt(it, screen) }','sensors?.takeIf { false }?.let { handTilt(it, screen) }'),
 ('PaperForms','13 a letter and its envelopes have no tool','aLetterIsFoldedAndPushedIntoBothEnvelopes','if (torn != null) tornSurface(torn) else folds?.let { foldSurface(it) }','if (torn != null) tornSurface(torn) else folds?.let { }'),
 ('CompareForms','13 a wrong verdict closes the tool','aVerdictThatNothingProvesLeavesTheMarksOnTheTable','        kit.session.routeAnswer(now, input, miss) { host.submit(it.target) }','        host.submit(input.target)'),
 ('CompareGestures','13 the enlarged picture cannot be pushed','whatTheFingersBringCloserIsWhatTheyTouch','pan.x / size.width, pan.y / size.height, center','0f * pan.x, 0f * pan.y, center'),
 ('ComparisonRestore','13 after Back the page he chose is gone','aChosenPageIsStillChosenAfterBack','if (id == null) emptyMap() else mapOf(OWNER to question, ITEM to id)','emptyMap<String, Any>()'),
 ('ComparisonRestore','13 after Back the enlarged pictures are whole again','whatWasBroughtCloserIsStillCloseAfterBack','if (scale != null && pan != null) frame.pose','if (scale != null && pan != null && scale < 1f) frame.pose'),
 ('CompareForms','13 a small phone cannot reach what lies under the pictures','theAnswerUnderTwoPicturesIsWithinReachOnASmallPhone','.verticalScroll(rememberScrollState())',''),
 ('LampView','17 after Back the pad that was brought closer is whole again','aSheetThatWasBroughtCloserIsStillCloseAfterBack','rememberSaveable(lamp, saver = Nearness.Saver)','remember(lamp)'),
 ('LampHands','17 the finger that stays after a pinch throws the lamp','twoFingersMoveTheSheetAndNeverTheLamp','pinched = pinched || event','pinched = event'),
 ('LightSurface','17 after Back the mark is not chosen','theLampHangsWhereItHung','var chosen by rememberSaveable(key)','var chosen by androidx.compose.runtime.remember(key)'),
 ('LampView','17 the page has no way to the stops for a reader','thePageItselfSendsTheLampToEveryStop','            STOPS.map { stop ->\n                CustomAccessibilityAction','            STOPS.take(1).map { stop ->\n                CustomAccessibilityAction'),
 ('LitSheet','17 the still of the right lies under the lamp on the left','theStillOfAStopIsWhatTheShaderShowsThere','seam(-lamp.at.x)','seam(lamp.at.x)'),
 ('TouchPlace','17 nobody sees which mark is chosen','?','then(if (chosen) ring else Modifier)','then(Modifier)'),
]),
('c',AP+TA,[
 ('ComparePlugin','13 a form that nobody draws leaves a blank tool','aFormThatNobodyDrawsIsAnsweredOnTheCard','            kit.fallback.Surface(request, host)\n','            if (view == null) kit.fallback.Surface(request, host)\n'),
 ('PluginWiring','13 in the app the papers on a table are blank','aNoteOnTheTableShowsItsWriting','?.forComparison(at.title, at.pack) ?: { null },','?.forComparison(at.title, at.pack)?.takeIf { false } ?: { null },'),
 ('P59Wiring','17 in Files a lifted sheet has no pictures of the light','aLowLampBringsTheNumberOutOfThePad','if (pictures == null) return','if (pictures == null || true) return'),
 ('DocPairView','13 the details push both pages out','theAnswerOverTwoPagesIsWithinReachOnASmallPhone','max = this@BoxWithConstraints.maxHeight / SHARES','max = this@BoxWithConstraints.maxHeight / 1'),
 ('CompareForms','13 the later picture stands where the earlier one is named','theEarlierPictureLiesOnTheLeftOfTheEdge','ComparisonFrame(view, first, last)','ComparisonFrame(view, last, first)'),
 ('CompareForms','13 a miss is not told','aMissIsToldWithoutBeingAskedFor','BasicText(missed, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)','BasicText(missed, style = body)'),
 ('ComparisonRestore','13 the ring of one question lies on the next one','?','takeIf { question == saved[OWNER] }?.also','also'),
 ('ComparePickView','13 the page he takes is not the one he touched, or none','aChosenPageIsStillChosenAfterBack','{ if (pick(item)) onPicked() }','{ if (pick(candidates.first())) onPicked() }'),
 ('PaperForms','13 the pages of the files app never reach a paper tool','aTornPageShowsItsWritingFromTheTopOn','papers?.invoke(sheet.source, words)','papers?.takeIf { false }?.invoke(sheet.source, words)'),
 ('LampHands','17 two fingers draw the lamp as well','twoFingersMoveTheSheetAndNeverTheLamp','if (pinched) pinch(event) else drag(event.calculatePan())','if (pinched) pinch(event)\n        drag(event.calculatePan())'),
 ('LightSurface','17 under the lamp overhead the marks can be found with a finger','bothRoadsOfferTheSamePlacesAtTheSameStops','for (dent in shown) TouchPlace','for (dent in relief.dents) TouchPlace'),
 ('PaperSays','17 a smooth page says nothing at all','whoOnlyHearsThePageFindsWhatWasPressedIntoItAndEveryTouchBringsHimOn','if (dents.isEmpty()) lexicon.text(P59Words.SMOOTH) else','if (dents.isEmpty()) "" else'),
 ('LampView','17 nobody is told what the light brought up','?','.liveRegion(polite = true)',''),
]),
]

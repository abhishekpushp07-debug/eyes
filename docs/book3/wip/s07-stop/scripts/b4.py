"""B1's breaks for P59.14 to .16 and the mends of the night, on the head with s07-land in it."""
S='surfaces/src/main/kotlin/studio/surfaces/'; P=S+'paper/'; C=S+'compare/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE={k:C+k+'.kt' for k in ('CompareSurface','CompareForms')}
BASE|={k:P+k+'.kt' for k in ('PaperForms','PaperDesk','HandSurface','HandTable','SheetPose','SheetView','Flights','MachineSurface','HabitRows','LayerSurface','PairStripView','InkFit','CutPair')}
BASE|={k:U+k+'.kt' for k in ('TypedLine','TypedSheet','TypedCut','TypedRows','MachineText','LampState')}
BASE|={'TypedPage':'apps/files/src/main/kotlin/studio/apps/files/doc/TypedPage.kt'}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*','--tests','*.Compar*']
Y=[':ui:phone:testDebugUnitTest','--tests','*.phone.paper.*']
F=[':apps:files:testDebugUnitTest','--tests','*Typed*','--tests','*Machine*']
G=[
('h',T+Y,[
 ('CompareSurface','13 the switch of a reader is off again after Back','?','Wipe(it, true in kept)','Wipe(it)'),
 ('CompareSurface','13 the finger that holds is saved as a switch','?','listOf(it.fraction, it.switched)','listOf(it.fraction, it.held)'),
 ('SheetPose','14 the finger on a page made larger means another letter','onAPageMadeLargerTheLetterUnderTheFingerIsCutOut','val corner = at + Offset(','val corner = Offset('),
 ('HandSurface','14 the reader hears no look before he cuts','aLetterSaysHowItIsWrittenBeforeItIsCutOut','"look" to trait.look','"look" to ""'),
 ('Flights','14 a letter that goes back leaves its hole','aLetterThatGoesBackLeavesNoHole','        if (flights.now === flight) flights.now = null\n',''),
 ('HandTable','14 after Back the strip is empty','theCutLettersStayWhereTheyWereLaid','writtenList({ it.rows() })','writtenList({ emptyList<String>() })'),
 ('TypedLine','15 a bar over two rows is drawn in the first alone','aBlackBarIsDrawnInEveryRowItRunsThrough','groupBy(::getLineForOffset).map { (line, letters) ->','groupBy(::getLineForOffset).entries.take(1).map { (line, letters) ->'),
 ('TypedSheet','15 an empty line is counted as a paragraph','theNumbersOnThePageAreTheOnesThatAreSpoken','if (line.isNotBlank()) paragraph++','paragraph++'),
 ('MachineText','15 a letter that prints pale is as black as the others','onlyTheDeclaredLetterCarriesTheHabit','PALE = 0.55f','PALE = 0.95f'),
 ('SheetView','14 no ring where nothing was found','aTapOnNothingLeavesARingThatFadesAndCostsNothing','if (!ask(it)) scope.launch','if (!ask(it) && false) scope.launch'),
 ('SheetView','14 a letter that is cut out leaves no hole','?','                    holes.forEach { hole(it, table, shade) }\n',''),
 ('PaperDesk','14 too little is shown and not told','theCutThatWaitsAndTooFewPairsAreToldWithoutBeingAskedFor','Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)\n    Row','Modifier, body)\n    Row'),
 ('MachineSurface','16 a touched habit is not pointed out','aTouchedHabitIsPointedOutOnBothPages','{ shown = row.id }','{ }'),
 ('MachineSurface','16 a habit that an update took away is still a proof','?','rows.any { it.id == habit }','true'),
 ('MachineSurface','16 after Back the rows he kept are gone','?','var kept by rememberSaveable(key)','var kept by remember(key)'),
 ('HabitRows','16 the two cuts never lie on one another','aFingerOnAHabitLaysItsTwoCutsOnOneAnother','                over,\n                Modifier.clear','                false,\n                Modifier.clear'),
 ('TypedSheet','16 a sunken letter is not marked on the page','?','for (place in places) shown.inkBoxes(place).forEach { mark(it, marks.pen) }','for (place in places) shown.inkBoxes(place).forEach { mark(it, Color.Transparent) }'),
 ('MachineText','15 the letter does not sink','onlyTheDeclaredLetterCarriesTheHabit','BaselineShift(-TWELFTH)','BaselineShift(0f)'),
]),
('i',T+Y+F,[
 ('PaperForms','13 the pages of the files app never reach a paper tool','aTornPageShowsItsWritingFromTheTopOn','papers?.invoke(sheet.source, words)','papers?.takeIf { false }?.invoke(sheet.source, words)'),
 ('SheetView','14 a hand that moves a page cuts letters','aHandThatMovesAPageCutsNothingOut','detectTapGestures { if (!ask(it)) scope.launch { ring.show(it) } }','detectTapGestures(onPress = { if (!ask(it)) scope.launch { ring.show(it) } })'),
 ('HandSurface','14 the letter that was cut out is not said to be gone: he hears nothing','?','if (spot == null || spot.box in holes(second)) {','if (spot == null) {'),
 ('HandTable','14 what he says is proved by the letters of the first page','?','Target.Hotspot(sheets.last().file, it)','Target.Hotspot(sheets.first().file, it)'),
 ('MachineSurface','16 after Back nothing is pointed out','theHabitHeLookedAtIsStillPointedOutAfterBack','var shown by rememberSaveable(key)','var shown by remember(key)'),
 ('HabitRows','16 the row says of the first page what the second does','aPageOfOneRowHasNoGapToBeMeasured','listOf(first, second).map { if (it in bare)','listOf(second, first).map { if (it in bare)'),
 ('TypedLine','15 a covered word is silent','?','if (bars.isEmpty()) return@remember Modifier','if (bars.size < 99) return@remember Modifier'),
 ('TypedSheet','15 every machine has the same line gap','everyRowKeepsTheGapOfItsMachine','size * (SINGLE * leading / WHOLE)','size * SINGLE'),
 ('TypedCut','16 the cut shows a word without the letter','?','.filter { letter in it }','.filter { true }'),
 ('SheetPose','14 what lies between the fingers slips away','?','val moved = centre - (centre - at) * (next / scale) + pan','val moved = at + pan'),
 ('HandTable','14 another letter of the trait does not take the place of the first','?','places.filterKeys(next::holds) + (cut to spot.index)','mapOf(cut to spot.index) + places.filterKeys(next::holds)'),
 ('HandSurface','14 with less motion the letter flies all the same','?','if (!still) {\n            flights.now','if (true) {\n            flights.now'),
 ('Flights','14 the letter lies on the strip before it has come','?','alpha = if (flights.now?.let { it.stays && it.cut == cut } == true) START else END','alpha = END'),
 ('MachineSurface','16 the habits below the edge are out of reach','whoGoesOnComesToEveryHabit','Modifier.weight(FILL).verticalScroll(rememberScrollState())','Modifier.weight(FILL)'),
 ('MachineSurface','16 the marks lie on the earlier paper and prove nothing','?','.map { Target.Hotspot(later.file, it) }','.map { Target.Hotspot(question.held.source.file.id, it) }'),
 ('HabitRows','16 the box does not say whether the row is kept','?','if (kept) P59Words.KEPT else P59Words.NOT_KEPT','P59Words.NOT_KEPT'),
 ('TypedLine','15 what was searched is not marked','?','AnnotatedString(it.text, it.spanStyles + marks)','AnnotatedString(it.text, it.spanStyles)'),
 ('TypedCut','16 one cut is higher than the other','?','maxOf(paper.height(trait), beside.height(trait))','paper.height(trait)'),
]),
]

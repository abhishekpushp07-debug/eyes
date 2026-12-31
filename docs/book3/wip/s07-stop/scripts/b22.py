S='surfaces/src/main/kotlin/studio/surfaces/'; A='apps/files/src/main/kotlin/studio/apps/files/'
BASE={'CoachedSurface':S+'coach/CoachedSurface.kt','LiftedPaper':A+'paper/LiftedPaper.kt','PaperInHand':A+'paper/PaperInHand.kt','DocumentScreen':A+'doc/DocumentScreen.kt','EpisodeFiles':A+'EpisodeFiles.kt',
 'P59Wiring':'app/src/main/kotlin/studio/app/book3/P59Wiring.kt','PhaseWiring':'app/src/main/kotlin/studio/app/book3/PhaseWiring.kt','P59LineWords':'script/model/src/main/kotlin/studio/script/model/words/P59LineWords.kt',
 'LampView':'ui/phone/src/main/kotlin/studio/ui/phone/paper/LampView.kt','PaperRow':S+'paper/LayerSurface.kt'}
T=[':apps:files:testDebugUnitTest','--tests','*.files.paper.*','--tests','*LiftFromReader*','--tests','*HeldPaperTest',':script:model:test','--tests','*PaperWordsTest','--tests','*WordKeysTest','--tests','*WordsTest',':app:testDebugUnitTest','--tests','*PaperFromFilesTest',':surfaces:testDebugUnitTest','--tests','*.paper.PaperReaderTest']
G=[
('N',T,[
 ('LiftedPaper','a finger on the lifted paper touches the file below','aHandOnThePaperNeverReachesTheFileBelow','            .pointerInput(Unit) { }\n',''),
 ('PaperInHand','what is in the first page is in every page','whatIsKnownOfAPaperLiesOnItsFirstPage','val first = page == FIRST','val first = page >= FIRST'),
 ('LiftedPaper','going back leaves the file instead of putting the paper down','goingBackPutsThePaperDownAndNothingElse','    PageBackHandler(putDown)\n',''),
 ('PaperInHand','the words of a picture are not said in the hand','theWordsOfAPictureAreReadOutOnItsPageAndInTheHand','    return PaperInHand(\n        told(file),','    return PaperInHand(\n        file.details.name,'),
 ('LiftedPaper','the file below is read out under the sheet','aPaperIsPutDownWhereItWasTaken','if (lifted == null) Modifier else Modifier.clearAndSetSemantics { }','Modifier'),
 ('DocumentScreen','a typed page has no word at its foot','everyPageCanBeLiftedAndTheReaderComesBackWhereItWas','    lift?.let { LiftWord { it(page.dec()) } }\n',''),
 ('P59Wiring','the app gives no pictures','aLowLampBringsTheNumberOutOfThePad','if (pictures == null) return','if (pictures != null) return'),
 ('P59Wiring','the app gives no tilt','theLampGoesWithThePhoneUntilHePutsThePaperDown','sensors?.let { handTilt(it, screen) }','sensors?.let { handTilt(it, screen) }?.takeIf { false }'),
 ('P59LineWords','a tool says that something is proof','noLineContainsAVerdict','"Too little to be sure. It takes {count}."','"Too little proof. It takes {count}."'),
 ('P59LineWords','a word is there in no language','everyKeyOfAPhaseHasItsWordsInThreeLanguages','                SHOW to Line("Apne paas se kuch dikhao", "अपने पास से कुछ दिखाओ", "Show something you have"),\n',''),
 ('CoachedSurface','the finger that pulls a divider comes up over a paper','allSixFormsAreAnsweredInARowAndTheCoachStaysSilent','if (kind == "compare" && form in paperForms)','if (kind == "" && form in paperForms)'),
]),
('O',T,[
 ('LiftedPaper','a turned phone puts the paper down','whoTurnsThePhoneStillHoldsThePaperInTheSameLight','var page by rememberSaveable(file)','var page by remember(file)'),
 ('LiftedPaper','the light goes on over the page while it is held to the light','aPaperToldByTheLightBehindSaysNothingBefore','if (through) held(','if (!through) held('),
 ('P59Wiring','the sensor runs on when the paper is put down','theLampGoesWithThePhoneUntilHePutsThePaperDown','AutoCloseable { held.observe(lifted = false','AutoCloseable { held.observe(lifted = true'),
 ('PhaseWiring','nobody calls the wiring','aLowLampBringsTheNumberOutOfThePad','        P59Wiring,\n',''),
 ('P59LineWords','the first line says that something is pressed in','theLineOfTheFirstTouchSaysWhatToDoAndNeverWhatIsThere','"Draw a finger across the page to lower the lamp"','"Lower the lamp to see what is pressed in"'),
 ('P59LineWords','the Hindi line has lost its number','everyLanguageSaysTheSameFacts','"{word}: {count} अक्षर कम"','"{word}: अक्षर कम"'),
 ('PaperRow','the first line is not there','theLightBehindNamesWhatLiesInThePaper','P59Words.START_LAYERS.takeIf { dark }','null'),
 ('PaperInHand','the picture is taken for a whole sheet','aPictureInTheHandKeepsItsShapeAndWhatIsKnownOfIt','        asset.shape(),\n','        PaperSize(),\n'),
]),
('P',T,[
 ('LiftedPaper','the lamp behind the page forgets its strength when the phone is turned','whoTurnsThePhoneStillHoldsThePaperInTheSameLight','rememberSaveable(layers, saver = BackLamp.saver(layers))','remember(layers)'),
 ('LiftedPaper','a reader is not told which light is on','whichOfTheTwoLightsIsOnIsSaid','.semantics { selected = on }','.semantics { selected = false }'),
 ('LiftedPaper','the words are too small for a thumb','everyWordHasRoomForAFinger','.sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)','.sizeIn(minWidth = TOUCH.dp)'),
 ('EpisodeFiles','a page of the real reader cannot be lifted','aPaperOfTheRealReaderIsTakenInTheHand','DocumentActions(save, submit, line, saved, lift)','DocumentActions(save, submit, line, saved, null)'),
]),
]

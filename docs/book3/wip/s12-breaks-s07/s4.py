S='surfaces/src/main/kotlin/studio/surfaces/'; P=S+'paper/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'; A='apps/files/src/main/kotlin/studio/apps/files/paper/'
BASE={'LayerSurface':P+'LayerSurface.kt','PaperDesk':P+'PaperDesk.kt','CoachedSurface':S+'coach/CoachedSurface.kt'}
BASE|={k:U+k+'.kt' for k in ('Dusk','HeldSheet','BackLamp')}; BASE|={k:A+k+'.kt' for k in ('LiftedPaper','PaperInHand')}
BASE['P59Words']='script/model/src/main/kotlin/studio/script/model/words/P59Words.kt'
T=[':surfaces:testDebugUnitTest','--tests','*.paper.*']; F=[':apps:files:testDebugUnitTest','--tests','*.files.paper.*']; W=[':script:model:test','--tests','*PaperWordsTest']
G=[
('L',T,[
 ('LayerSurface','18 MEND OUT: a turned phone puts out the lamp behind the page','aTurnedPhoneKeepsTheLampAndTheChosenPlace','rememberSaveable(key, saver = BackLamp.saver(layers))','androidx.compose.runtime.remember(key)'),
 ('Dusk','18 MEND OUT, its second half: an empty sheet is bright on the far side','aSheetWithNothingInItIsBrightOnTheSideOfTheLamp','val at = center + Offset(','val at = center - Offset('),
 ('HeldSheet','18 a watermark comes up as a dark blot','?','PaperLayer.Kind.RUBBED_OUT -> BlendMode.Screen','PaperLayer.Kind.RUBBED_OUT -> BlendMode.Multiply'),
 ('CoachedSurface','23 MEND OUT: the finger that pulls a divider comes up over a paper','allSixFormsAreAnsweredInARowAndTheCoachStaysSilent','if (kind == "compare" && form in paperForms)','if (kind == "" && form in paperForms)'),
]),
('M',T,[
 ('HeldSheet','18 everything in the paper is there at the first glimmer','?','layers[at].strength(strength)','(if (strength > BackLamp.DARK) 1f else 0f)'),
 ('BackLamp','18 the finger cannot pull the lamp up','?','                        set(it.position.x)\n',''),
 ('LayerSurface','18 the reader does not hear what comes up','stepsOfTenNameWhatComesUpOnce','Modifier.say(lamp.risen.says(lex))','Modifier.say("")'),
 ('PaperDesk','23 nothing says how to begin under the lamp','aLowLampNamesWhatWasPressedIntoThePage','if (start != null) BasicText','if (start == "") BasicText'),
]),
('N',F,[
 ('LiftedPaper','22 MEND OUT: a finger on the lifted paper touches the file below','aHandOnThePaperNeverReachesTheFileBelow','            .pointerInput(Unit) { }\n',''),
 ('PaperInHand','22 what is in the first page is in every page','whatIsKnownOfAPaperLiesOnItsFirstPage','val first = page == FIRST','val first = page >= FIRST'),
 ('LiftedPaper','22 going back leaves the file instead of putting the paper down','goingBackPutsThePaperDownAndNothingElse','    PageBackHandler(putDown)\n',''),
]),
('O',F,[
 ('LiftedPaper','22 a turned phone puts the paper down','?','var page by rememberSaveable(file)','var page by remember(file)'),
 ('LiftedPaper','22 the lamp behind the page forgets its strength when the phone is turned','?','rememberSaveable(layers, saver = BackLamp.saver(layers))','remember(layers)'),
 ('LiftedPaper','22 the light goes on over the page while it is held to the light','aPaperToldByTheLightBehindSaysNothingBefore','if (through) held(','if (!through) held('),
]),
('W',W,[
 ('P59Words','23 a tool says that something is proof','noLineContainsAVerdict','"Too little to be sure yet."','"Too little proof yet."'),
 ('P59Words','23 the first line says that something is pressed in','theLineOfTheFirstTouchSaysWhatToDoAndNeverWhatIsThere','"Draw a finger across the page to lower the lamp"','"Lower the lamp to see what is pressed in"'),
]),
]

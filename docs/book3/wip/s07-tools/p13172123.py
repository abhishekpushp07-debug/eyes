P='surfaces/src/main/kotlin/studio/surfaces/paper/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE=dict(l=P+'LightSurface.kt',b=P+'BarSurface.kt',r=P+'BarRuler.kt',f=P+'PaperForms.kt',d=P+'PaperDesk.kt',y=P+'LayerSurface.kt',m=P+'MachineSurface.kt',
 c='surfaces/src/main/kotlin/studio/surfaces/compare/CompareForms.kt',s=U+'PaperSays.kt',w='script/model/src/main/kotlin/studio/script/model/words/P59Words.kt')
t=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*']
G=[
('A',t,[
 ('l','17 every dent can be touched in any light','bothRoadsOfferTheSamePlacesAtTheSameStops','for (dent in shown) TouchPlace','for (dent in relief.dents) TouchPlace'),
 ('b','21 Hindi letters counted by the machine','aHindiWordIsMeasuredAsItIsRead','Graphemes.count(word.trim())','word.trim().length'),
 ('r','21 every letter in the first cell','theMeasureAndTheWordGoOnInTheNextRow','minOf(index, cells.lastIndex)','minOf(FIRST, cells.lastIndex)'),
 ('b','21 the touched copy is not saved','theBarOfTheSecondCopyStaysTheOneOfTheSecondCopy','BarChoice(copy?.toIntOrNull() ?: FIRST, bar, word)','BarChoice(FIRST, bar, word)'),
 ('c','13 a wrong answer goes to the host at once','aVerdictThatNothingProvesLeavesTheMarksOnTheTable','kit.session.routeAnswer(state, input, miss) { host.submit(it.target) }','host.submit(input.target)'),
 ('f','13 a folded sheet has no table','aLetterIsFoldedAndPushedIntoBothEnvelopes','else folds?.let { foldSurface(it) }','else folds?.let { }'),
]),
('B',t,[
 ('l','17 a place out of the light is still an answer','bothRoadsOfferTheSamePlacesAtTheSameStops','val dent = shown.firstOrNull','val dent = relief.dents.firstOrNull'),
 ('r','21 no line says its copy','everyLineAndEveryBarSaysWhichCopyItIsOn','text else "$name. $text"','text else text'),
 ('r','21 the second row cannot be touched','theSecondRowIsTouchedAsWell','until maxOf(rows().size, ROW)','until ROW'),
 ('b','21 too long said as too short','aWordSaysByHowManyLettersItIsWrong','over > BarChoice.FIRST -> P59Words.WORD_LONG','over < BarChoice.FIRST -> P59Words.WORD_LONG'),
 ('l','23 nothing says what the hands can do','aLowLampNamesWhatWasPressedIntoThePage','P59Words.START_LIGHT.takeIf { overhead }','P59Words.START_LIGHT.takeIf { false }'),
 ('y','23 the line stays when the lamp is on','theLightBehindNamesWhatLiesInThePaper','P59Words.START_LAYERS.takeIf { dark }','P59Words.START_LAYERS'),
 ('d','23 too few places are sent','charactersOfTwoNotesAreCutOutAndSaidToBeOneHand','start.takeIf { proof.isEmpty() }','null'),
]),
('C',t,[
 ('b','21 with two copies the bar is no answer','twoCopiesLetTheBarItselfBeTheAnswerAndCountTheirInk','if (words.isEmpty()) return place',''),
 ('b','21 the word laid over is not saved','theWordStaysOverItsBar','BarChoice(copy?.toIntOrNull() ?: FIRST, bar, word)','BarChoice(copy?.toIntOrNull() ?: FIRST, bar, null)'),
 ('l','17 the lamp is forgotten','theLampHangsWhereItHung','rememberSaveable(key, saver = LampState.Saver) { LampState() }','remember(key) { LampState() }'),
 ('s','23 an empty side says nothing','bothRoadsOfferTheSamePlacesAtTheSameStops','if (dents.isEmpty()) lexicon.text(P59Words.SMOOTH) else','if (dents.isEmpty()) "" else'),
 ('c','13 a form nobody draws leaves the table empty','aFormThatNobodyDrawsIsAnsweredOnTheCard','"pick" to { scene -> pickFile(scene) }','"pick" to { scene -> pickFile(scene) },\n        "unheard of" to { _ -> }'),
]),
]

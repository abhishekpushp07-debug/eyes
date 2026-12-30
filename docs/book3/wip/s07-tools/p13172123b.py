P='surfaces/src/main/kotlin/studio/surfaces/paper/'; U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE=dict(l=P+'LightSurface.kt',b=P+'BarSurface.kt',r=P+'BarRuler.kt',f=P+'PaperForms.kt',d=P+'PaperDesk.kt',y=P+'LayerSurface.kt',m=P+'MachineSurface.kt',
 c='surfaces/src/main/kotlin/studio/surfaces/compare/CompareForms.kt',s=U+'PaperSays.kt',w='script/model/src/main/kotlin/studio/script/model/words/P59Words.kt')
t=[':surfaces:testDebugUnitTest','--tests','*.paper.*','--tests','*.compare.*']
G=[
('A2',t,[
 ('b','21 the touched copy is not saved','theBarOfTheSecondCopyStaysTheOneOfTheSecondCopy','BarChoice(copy?.toIntOrNull() ?: FIRST, bar, word)','BarChoice(FIRST, bar, word)'),
 ('c','13 a wrong answer goes to the host at once','aVerdictThatNothingProvesLeavesTheMarksOnTheTable','kit.session.routeAnswer(state, input, miss) { host.submit(it.target) }','host.submit(input.target)'),
 ('f','13 a folded sheet has no table','aLetterIsFoldedAndPushedIntoBothEnvelopes','else folds?.let { foldSurface(it) }','else folds?.let { }'),
 ('d','23 nothing says how to begin with letters','charactersOfTwoNotesAreCutOutAndSaidToBeOneHand','start.takeIf { proof.isEmpty() }','null'),
]),
]

P='surfaces/src/main/kotlin/studio/surfaces/paper/'
BASE={k:P+k+'.kt' for k in ('TornTable','TornHand','TornAside','TornSurface','PaperDesk','BarHand','BarSurface')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.TornTrayTest','--tests','*.paper.TornStepsTest','--tests','*.paper.BarDragTest']
G=[
('A',T,[
 ('TornTable','let go where it hangs','aPieceLetGoOverTheTrayOrOverTheOtherHalfStillLiesOnTheTable','fit.released(fit.moved(pose), reach)','fit.released(pose, reach)'),
 ('PaperDesk','a short tray scrolls again','onAShortTrayTheHandMaySetOutSideways','horizontalScroll(scroll, scroll.canScrollForward || scroll.canScrollBackward)','horizontalScroll(scroll)'),
 ('BarSurface','only() gives nothing','onTheOnlyBarANameIsLaidAtOnce','.singleOrNull()\n','.singleOrNull().takeIf { false }\n'),
 ('BarHand','no reach beside a bar','aFingerBesideABarStillMeansIt','box.away(finger) <= reach','box.away(finger) <= reach * 0'),
 ('BarHand','a hidden bar counts','aBarThatIsScrolledAwayTakesNoName','spot to it.boundsInRoot()','spot to androidx.compose.ui.geometry.Rect(it.localToRoot(Offset.Zero), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat()))'),
 ('TornHand','the thumb goes with the hand all the way','thePaperInTheTrayGoesWithTheFirstStepOfTheFinger','step.pressed && !step.isConsumed','step.pressed'),
 ('TornHand','the piece before takes the height away','thePieceInTheHandIsOverEverythingUntilItRests','if (piece == null) above = false','above = false'),
]),
('B',T,[
 ('BarSurface','only() gives the first of several','aNameDroppedOnNothingWaitsForABar','.singleOrNull()\n','.firstOrNull()\n'),
 ('BarHand','slip.home does not reset','theSlipFollowsTheFingerAndLiesInItsPlaceAgain','        way = Offset.Zero\n        held','        held'),
 ('TornSurface','the held half is on its side at once','theHeldHalfGoesToItsSideInSmallSteps','.then(hand.aside.beside())',''),
]),
('C',T,[
 ('BarHand','the slip does not follow','theSlipFollowsTheFingerAndLiesInItsPlaceAgain','translationX = slip.way.x','translationX = 0f'),
 ('TornAside','without motion it slides all the same','theHeldHalfGoesToItsSideInSmallSteps','if (milliseconds == NOW) {','if (milliseconds < NOW) {'),
]),
('D',T,[
 ('BarHand','every step is a drag','theSlipFollowsFromTheFirstStepOfTheFinger','taken = taken || way.getDistance() > viewConfiguration.touchSlop','taken = true'),
]),
]

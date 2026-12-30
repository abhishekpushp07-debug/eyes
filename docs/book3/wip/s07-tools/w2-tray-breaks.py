P='surfaces/src/main/kotlin/studio/surfaces/paper/'
BASE={k:P+k+'.kt' for k in ('TornTable','TornHand','TornAside','TornSurface','TornPose','PaperDesk','BarHand','BarSurface')}
T=[':surfaces:testDebugUnitTest','--tests','*.paper.TornTrayTest','--tests','*.paper.TornStepsTest','--tests','*.paper.BarDragTest']
# What two fingers, a lost hand and a second question do to the paper, and what lies on top.
N=[':surfaces:testDebugUnitTest']+[x for t in ('TornFingersTest','TornTrayTest','TornPoseTest','BarSlipTest','BarSurfaceTest','PaperOnTopTest') for x in ('--tests','*.paper.'+t)]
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
('E',N,[
 ('TornSurface','a second finger may settle the piece in the hand','aSecondFingerOnTheWordLaysNothing','        if (hand.holds) return\n',''),
 ('BarHand','a finger that is still there takes over','whenTheFirstFingerGoesThePieceIsLetGo','firstOrNull { it.id == finger }','let { all -> all.firstOrNull { it.pressed } ?: all.firstOrNull() }'),
 ('BarHand','the bars of the question before are kept','aNameFindsItsBarWhenTheQuestionIsAskedAgain','remember(this, copy, bar)','remember(copy, bar)'),
 ('BarHand','a hand that is taken away drops the name','aHandThatIsTakenAwayLaysNothing','if (let && taken)','if (taken)'),
 ('TornPose','over the other half counts as against it','aPieceOverTheOtherDoesNotLieAgainstIt','abs(pose.away - it.rest) <= TOUCHING','pose.away - it.rest <= TOUCHING'),
 ('TornTable','a landed piece still passes over paper','aPieceThatHasLandedIsPushedAndDoesNotPassOver','        if (lain == to) over = false\n',''),
 ('BarSurface','a bar that both copies have is left out','aBarThatBothCopiesHaveCanBeTouchedAndIsAMiss','copy.bars.filter { it.line == row.inc() }','copy.bars.filter { bar -> bar.line == row.inc() && copies.none { it !== copy && it.bars.any { o -> o.letters == bar.letters } } }'),
]),
('F',N,[
 ('TornSurface','a touch on another piece takes away the one in the hand','aSecondFingerThatTouchesTheOtherPieceChangesNothing','{ if (!hand.holds) chosen = it }','{ chosen = it }'),
 ('TornHand','a second finger takes over before the piece is taken','whenTheFirstFingerGoesBeforeItTookThePieceNothingIsTaken','start.id != down.id || ',''),
 ('BarHand','a slip on its way home goes on under the finger','aSlipThatIsCaughtOnItsWayHomeStaysWithTheFinger','        going?.cancel()\n',''),
 ('BarHand','the slip is under the other names','aNameInTheHandIsOverTheOtherNames','.zIndex(if (slip.held) AWAY else THERE)','.zIndex(THERE)'),
 ('TornSurface','the piece in the hand is under the tray','aPieceInTheHandIsOverTheTray','.zIndex(hand.height)',''),
 ('BarHand','a slip that loses its finger hangs there','aPaperThatLosesItsFingerGoesHome','} finally {','} catch (gone: kotlin.coroutines.cancellation.CancellationException) {\n                    throw gone\n                }\n                run {'),
]),
('G',N,[
 ('TornHand','two pieces in one hand','aSecondFingerThatDragsTheOtherPieceTakesNothing','takeIf { !holds }','takeIf { true }'),
 ('TornHand','a thumb that loses its finger hangs there','aPaperThatLosesItsFingerGoesHome','            } finally {\n                slip.home()\n            }','            } catch (gone: kotlin.coroutines.cancellation.CancellationException) {\n                throw gone\n            }\n            slip.home()'),
 ('TornTable','a second finger may move the piece in the hand','aSecondFingerOnThePieceMovesAndSettlesNothing','if (!hand.holds) table.drag','table.drag'),
 ('TornHand','the next piece goes on from the size of the one before','aHandQuickerThanThePaperHoldsOnlyTheNewPiece','animate(NONE, WHOLE','animate(grown, WHOLE'),
]),
]

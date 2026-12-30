W='app/src/main/kotlin/studio/app/book3/P70Wiring.kt'; H='hearing/HearingScreen.kt'; U='hearing/Hush.kt'; P='hearing/HearingPlugin.kt'
MODULE='app'; SKIP=[]
R='P70RoadsTest'
BREAKS=[
(W,'choices = at.tools.feedback.choices','choices = at.tools.feedback.choices.takeIf { !# }','P70RoadsTest#afterThreeMissesEveryWordCanBeReached'),
(U,'            back()\n','            if (!#) back()\n','P70RoadsTest#aPaperLaidDownBeforeHeWasCalledAwayIsHeard'),
(H,'(left * SAID)','(left * if (#) 1f else SAID)',R),
(H,'val left = page.maxHeight - foot.height','val left = if (#) page.maxHeight else page.maxHeight - foot.height',R),
(H,'val foot = edge.measure(free)','val foot = edge.measure(if (#) free.copy(maxHeight = 0) else free)',R),
(H,'Column(Modifier.goesOn(scroll).verticalScroll(scroll))','Column(if (#) Modifier else Modifier.goesOn(scroll).verticalScroll(scroll))',R),
(P,'val now = session.state.value\n                            now','val now = if (#) state else session.state.value\n                            now','P70ErrandTest#heFetchesAPaperHeHasKept'),
(W,'listOf(room) + ALIKE.map(room::asked)','listOf(room) + (if (#) emptyList() else ALIKE).map(room::asked)','P70WiringTest#theRoomStandsFromItsFirstWordToItsLast'),
(W,'at.owner, at.title.cast, at.pack.pins','at.owner, at.title.cast, if (#) emptyList() else at.pack.pins','P70RoadsTest#whereverHeHasBeenHeCanGoOn'),
]

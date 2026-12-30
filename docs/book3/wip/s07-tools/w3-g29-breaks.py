"""What G29 and P59.10 promise, broken on purpose: python3 docs/book3/wip/s07-tools/rungrp.py docs/book3/wip/s07-tools/w3-g29-breaks.py"""
S='surfaces/src/main/kotlin/studio/surfaces/paper/'
U='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
BASE={'L':S+'LayerSurface.kt','V':S+'SheetView.kt','P':S+'SheetPose.kt','T':U+'TouchPlace.kt','I':S+'InkFit.kt','Y':S+'Lying.kt','R':U+'PairStripView.kt'}
T=[':surfaces:testDebugUnitTest']+[x for c in ('LayerHandsTest','SheetPoseTest','InkFitTest') for x in ('--tests','*paper.'+c)]
two='twoFingersBringThePageCloserAndNothingElse'; finds='aFingerFindsAPlaceWhereItIsSeen'
chosen='theChosenPlaceStaysChosenUntilItIsUsed'; small='ofTwoPlacesOverOneAnotherTheSmallerIsMeant'
large='aPlaceIsAsLargeAsItIsSeenAndNeverTooSmallForAFinger'; lost='thePageIsNeverLostAndComesBack'
onplace='aFingerOnAPlaceDoesNotStopThePinch'
reader='theReaderHasTheSameWordsAndActionsOnALargerPage'
mid='whatLiesInTheMiddleStaysThereWhenThePhoneIsTurned'; none='aSheetThatHasNoWindowYetLiesAtItsCorner'
line='aLowerWindowStillShowsTheFirstLine'; ratio='twoCutsOfDifferentHeightLieAtTheTrueRatio'
strip='theStripDrawsBothCutsAtTheirTrueRatio'; known='theHeightIsKnownBeforeTheSearchIsOver'
G=[
 ('g1',T,[
  ('L','clip',two,'                .clipToBounds()\n',''),
  ('T','smaller on top',small,'            .zIndex(WHOLE - (place.width * place.height).toFloat())\n',''),
  ('T','least width',large,'(place.width * page.width).roundToInt().coerceAtLeast(least)','(place.width * page.width).roundToInt()'),
  ('L','chosen forgotten on zoom',chosen,'rememberSaveable(key) { mutableStateOf(first) }','remember(pose.scale) { mutableStateOf(first) }'),
  ('P','middle on turning',mid,'if (turned) window.center - (old.center - at) * (window.width / old.width) else at','at'),
  ('R','equal heights on the strip',strip,'Modifier.height((first * tall).dp)','Modifier.height(first.dp)'),
  ('Y','height only after the search',known,'Laid(height = it.tall(apart))','Laid()'),
 ]),
 ('g2',T,[
  ('V','corner of the window',two,'centre - corner()','centre'),
  ('L','places stay on the small page',finds,'{ Rect(pose.at, it * pose.scale) }','{ Rect(androidx.compose.ui.geometry.Offset.Zero, it) }'),
  ('T','over the edge',large,'coerceAtMost(room.toDouble()).coerceAtLeast(EDGE)','coerceAtMost(room.toDouble())'),
  ('P','kept in the window',lost,'        scale = next\n        keep(moved)','        scale = next\n        at = moved'),
  ('P','no window yet',none,'old.width > START && ',''),
  ('Y','shape of the picture',ratio,'(second.height / first.height).toFloat() * apart','(second.height / first.height).toFloat()'),
  ('R','taller one fills the strip',strip,'LOW / tall.coerceAtLeast(ALIKE)','LOW / 1f'),
 ]),
 ('g3',T,[
  ('V','page is not drawn larger',two,'        scaleX = pose.scale\n        scaleY = pose.scale\n',''),
  ('T','least room swells',large,'TOUCH.dp.roundToPx()','(TOUCH.dp.toPx() * page.width / room.maxWidth).roundToInt()'),
  ('L','places leave the reader',reader,'for (layer in lamp.shown) {','for (layer in lamp.shown.filter { pose.scale == 1f || it.id == chosen }) {'),
  ('P','late bar',line,' && old.width != window.width',''),
 ]),
 ('g4',T,[('L','no hands',two,'                .sheetHands(pose) { pose.corner },\n','                ,\n')]),
 ('g5',T,[
  ('V','a finger on a place ends the pinch',onplace,'while (event.changes.any { it.pressed })','while (event.changes.any { it.pressed } && (held || event.changes.none { it.isConsumed }))'),
  ('V','every touch pushes the page',finds,'|| way.getDistance() > viewConfiguration.touchSlop','|| true'),
 ]),
]

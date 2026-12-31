N='statement/Pen.kt'
C='statement/PlaceChooser.kt'; U='statement/StatementSurface.kt'
M='PlaceChooserTest StatementDeskTest StatementLargestTest'
SKIP=['theSentencesUnderTheThumb','aWrittenLineIsOpen','theSentencesInHindi','theSentencesInHinglish']
BREAKS=[
(C,'if (sentence.standing) look.hand else look.pencil','if (sentence.standing && !#) look.hand else look.pencil',M),
(U,'val ready = remember(place)','val ready = remember(if (#) 0 else place)',M),
(U,'    LaunchedEffect(place) {\n        delay','    LaunchedEffect(if (#) 0 else place) {\n        delay',M),
(C,'        Arrangement.Bottom,\n    ) {\n        for','        if (#) Arrangement.Top else Arrangement.Bottom,\n    ) {\n        for',M),
(C,'        .heightIn(min = Studio.dimens.minTouchTarget)\n','        .heightIn(min = if (#) 24.dp else Studio.dimens.minTouchTarget)\n',M),
(C,'    touch\n        .fillMaxWidth()\n','    touch\n        .then(if (#) Modifier else Modifier.fillMaxWidth())\n',M),
(C,'.graphicsLayer { alpha = shown.value }','.graphicsLayer { alpha = if (#) START else shown.value }',M),
(C,'if (ready && !Studio.reduceMotion) MotionTokens','if (ready && (!Studio.reduceMotion || #)) MotionTokens',M),
(U,'Modifier.heightIn(max = most)','Modifier.heightIn(max = if (#) most / 3 else most)',M),
(N,'it > place && it !in touched','(it > place || #) && it !in touched',M),
(U,'val key = state.playback to writing.ask','val key = (if (#) 0L else state.playback) to writing.ask',M),
(U,'remember(pen.page, open, pen.asked, blank) { pen.sheet(blank) }','remember(pen.page, if (#) 0 else open, pen.asked, blank) { pen.sheet(blank) }',M),
(U,'remember(pen.page, open) { open?.let(pen::choice) }','remember(pen.page, if (#) 0 else open) { open?.let(pen::choice) }',M),
(U,'val acts = remember(pen)','val acts = remember(if (#) 0 else pen)',M),
(U,'remember(state) { reader.open(state)','remember(if (#) 0 else state) { reader.open(state)',M),
(N,'if (signed == null) open = place','if (!# && signed == null) open = place',M),
(C,'remember(choice.place) { ScrollState(NOTHING) }','remember(if (#) 0 else choice.place) { ScrollState(NOTHING) }',M),
(C,'            .paperGoesOn(scroll, look.ink)\n','            .then(if (#) Modifier else Modifier.paperGoesOn(scroll, look.ink))\n',M),
(C,'            .background(look.ink.paper)\n            .drawWithContent','            .then(if (#) Modifier else Modifier.background(look.ink.paper))\n            .drawWithContent',M),
(N,'            keep(next)\n','            if (!#) keep(next)\n',M),
(N,'        open = after(place)\n','        if (!#) open = after(place)\n',M),
(N,'open?.let { put(page.takeBack(it)) }','open?.let { put(if (#) page else page.takeBack(it)) }',M),
]

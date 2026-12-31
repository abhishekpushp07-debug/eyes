P='statement/StatementPage.kt'; I='statement/Ink.kt'
G='StatementPageTest StatementInkTest StatementDeskTest WetInkTest PlaceChooserTest StatementLargestTest#aStatementOfFortyLinesIsWrittenByAFinger'
SKIP=['theEmptyPage','halfWrittenWithALineTakenBack','everyLineWritten','hindi','hinglish','theSentencesUnderTheThumb','aWrittenLineIsOpen','theSentencesInHindi','theSentencesInHinglish']
BREAKS=[
(P,'LaunchedEffect(open, lines) {','LaunchedEffect(open, if (#) 0 else lines) {',G),
(P,'val touched = rememberUpdatedState(touch)','val touched = if (#) remember { androidx.compose.runtime.mutableStateOf(touch) } else rememberUpdatedState(touch)',G),
(P,'val hand = remember(look, scroll)','val hand = remember(if (#) 0 else look, scroll)',G),
(I,'return remember(colors, type) { StatementLook','return remember(if (#) 0 else colors, type) { StatementLook',G),
(I,'val stroke = remember { Animatable(if (line.struck) END else START) }','val stroke = remember { Animatable(if (line.struck && !#) END else START) }',G),
(I,'if (still || !line.struck) stroke.snapTo(to)','if ((still && !#) || !line.struck) stroke.snapTo(to)',G),
(I,'LaunchedEffect(line.struck) {','LaunchedEffect(if (#) 0 else line.struck) {',G),
(I,'style = if (line.struck) look.struck else look.hand','style = if (line.struck && !#) look.struck else look.hand',G),
(P,'}.heightIn(min = high)','}.heightIn(min = if (#) 0.dp else high)',G),
(P,'remember(at, lines, lexicon) { lines.spoken','remember(at, if (#) 0 else lines, lexicon) { lines.spoken',G),
(I,'bottom = foot[row])','bottom = if (#) size.height else foot[row])',G),
(P,'        breath.snapTo(END)\n','        if (!#) breath.snapTo(END)\n',G),
(P,'max(Studio.dimens.minTouchTarget,','max(if (#) 0.dp else Studio.dimens.minTouchTarget,',G),
(I,'LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)','LineHeightStyle(LineHeightStyle.Alignment.Center, if (#) LineHeightStyle.Trim.Both else LineHeightStyle.Trim.None)',G),
(P,'            .verticalScroll(scroll)\n','            .then(if (#) Modifier else Modifier.verticalScroll(scroll))\n',G),
(I,'val far = run.value','val far = if (#) listOf(run.value).first() else run.value',G),
(I,'drawWritten(whole * far)','drawWritten(whole * if (#) far * far else far)',G),
(I,'val pencil: TextStyle = hand.copy(color = ink.quiet)','val pencil: TextStyle = hand.copy(color = if (#) ink.hair else ink.quiet)',G),
(I,'            color = ink.own,\n','            color = if (#) ink.hair else ink.own,\n',G),
(P,'for (line in sheet.head) Text(line, Modifier, look.printed, look.ink.quiet)','for (line in sheet.head) Text(line, Modifier, look.printed, if (#) look.ink.hair else look.ink.quiet)',G),
(P,'            .fillMaxWidth()\n            .bringIntoViewRequester(sight)','            .then(if (#) Modifier else Modifier.fillMaxWidth())\n            .bringIntoViewRequester(sight)',G),
(I,'drawStrike(strike, gone, pen','drawStrike(strike, if (#) gone / 2 else gone, pen',G),
(P,'hand.scroll.viewportSize to hand.scroll.maxValue','hand.scroll.viewportSize to if (#) 0 else hand.scroll.maxValue',G),
]

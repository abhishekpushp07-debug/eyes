import runpy
g=runpy.run_path('docs/book3/wip/s07-tools/w3-own-breaks.py'); BASE=dict(g['BASE'])|{k:'surfaces/src/main/kotlin/studio/surfaces/paper/'+k+'.kt' for k in ('FoldTable','FoldStage','FoldSurface')}; G0={n:(t,r) for n,t,r in g['G']}
T=g['T']; UI='ui/phone/src/main/kotlin/studio/ui/phone/paper/'
Y=[':ui:phone:testDebugUnitTest','--tests','*.phone.paper.*']+T
G=[
('green',Y,[]),
('a',T,G0['a'][1]+[
 ('LightSurface','17 own: a mark out of the light is still an answer','bothRoadsOfferTheSamePlacesAtTheSameStops','shown.firstOrNull { it.id == chosen }','relief.dents.firstOrNull { it.id == chosen }'),
 ('TypedSheet','16 own: a sunken letter is not marked on the page','?','for (place in places) shown.inkBoxes(place).forEach { mark(it, marks.pen) }','Unit'),
 ('FoldTable','20 own: a packet that is folded again stays in its envelope','aPacketComesOutBeforeItIsFoldedAgain','        slide.snapTo(OUT)\n        pose = pose.tap(crease)','        pose = pose.tap(crease)'),
 ('FoldStage','20 own: a finger on a crease folds nothing','?','hands.launch { table.fold(table.sheet.nearest(table.pose, at), time) }','hands.launch { table.sheet.nearest(table.pose, at) }'),
 ('FoldSurface','20 own: a packet that is too wide is said to stand out','aLetterIsFoldedAndPushedIntoBothEnvelopes','wide > NONE ->','wide < NONE ->'),
 ('ComparePlugin','13 own: a form that nobody draws leaves a blank tool','aFormThatNobodyDrawsIsAnsweredOnTheCard','            kit.fallback.Surface(request, host)\n','            if (view == null) kit.fallback.Surface(request, host)\n'),
]),
('b',T,G0['b'][1]+[
 ('SheetView','14 own: a letter that is cut out leaves no hole','?','                    holes.forEach { hole(it, table, shade) }\n',''),
 ('FoldStage','20 own: a finger cannot push the packet','?','table.push(way / pixels)','table.push(NONE)'),
 ('ComparePlugin','13 own: the table goes while the story shows no question','allSixFormsAreAnsweredInARowAndTheCoachStaysSilent','?: last.value','?: now'),
]),
('u1',Y,[
 ('TypedLine','15 a black bar is not drawn','aBlackBarIsDrawnInEveryRowItRunsThrough','drawRect(ink, box.topLeft, box.size)','Unit'),
 ('TypedSheet','15 the page forgets its margin','?','maxWidth * habits.margin / WHOLE','maxWidth * 12 / WHOLE'),
 ('TypedSheet','15 every machine has the same line gap','everyRowKeepsTheGapOfItsMachine','size * (SINGLE * leading / WHOLE)','size * SINGLE'),
 ('MachineText','15 after a full stop there is one space, whatever the machine does','theRoomAfterAFullStopIsWiderAndNoLetterIsAdded','val more = (habits?.afterStop ?: ONE) - ONE','val more = NONE'),
]),
('u2',Y,[
 ('TypedLine','15 a bar over two rows is drawn in the first alone','aBlackBarIsDrawnInEveryRowItRunsThrough','groupBy(::getLineForOffset).map { (line, letters) ->','groupBy(::getLineForOffset).entries.take(1).map { (line, letters) ->'),
 ('TypedSheet','15 an empty line is counted as a paragraph: the eye reads other numbers than the ear hears','?','if (line.isNotBlank()) paragraph++','paragraph++'),
 ('MachineText','15 a letter that prints pale is as black as the others','onlyTheDeclaredLetterCarriesTheHabit','PALE = 0.55f','PALE = 0.95f'),
]),
]

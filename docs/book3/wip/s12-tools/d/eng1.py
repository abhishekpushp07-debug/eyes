from mut import *
T='engine/src/main/kotlin/studio/engine/query/Timelines.kt'; S='engine/src/main/kotlin/studio/engine/query/TimelineSources.kt'
C='script/model/src/main/kotlin/studio/script/model/words/CallWords.kt'
M=[
(T,'clocks.filter { it.id in set }.associate',[('every clock turned','clocks.associate')]) if False else
(T,'offsets[it.clock] ?: RIGHT',[('no clock turns','RIGHT')]),
(T,'clocks.filter { it.id in set }',[('all clocks turn','clocks')]),
(T,'frame !== session.state.value || frame.view.pack?.header != pack.header',[('old frame counts','frame.view.pack?.header != pack.header'),('other episode counts','frame !== session.state.value')]),
(T,'kept.messages.filter { it.sent !in used }',[('a stated message twice','kept.messages')]),
(T,'(table.lanes + laid.mapNotNull { it.first }).distinctBy { it.id }',[('lanes twice','(table.lanes + laid.mapNotNull { it.first })'),('nameless first','(laid.mapNotNull { it.first } + table.lanes).distinctBy { it.id }')]),
(T,'known.filter { it.id in taken }',[('empty lanes shown','known')]),
(T,'it.told == null || it.id in told',[('every clock known','true'),('only told clocks','it.id in told')]),
(T,'table.lanes.any { it.id == fact.lane && it.contact == kept.sent.by }',[('every stated msg back to number','true'),('stated msg never back','false'),('lane id not compared','table.lanes.any { it.contact == kept.sent.by }')]),
(T,'if (lane == null) fact else fact.copy(lane = lane.id)',[('stated fact keeps lane','fact'),('nameless fact loses place','if (lane == null) fact else fact.copy(lane = lane.id, place = null)'),('nameless fact loses clock','if (lane == null) fact else fact.copy(lane = lane.id, clock = null)')]),
(T,'nameless(sent) ?: table.lanes.firstOrNull { it.contact == sent.by }',[('own msg of number to person','table.lanes.firstOrNull { it.contact == sent.by }'),('table lane of sender ignored','nameless(sent)')]),
(T,'sent.by == view.raw.player || senderName(sent.thread, sent.by) != null',[('his own words nameless','senderName(sent.thread, sent.by) != null'),('never nameless','true')]),
(T,'LaneId("$NAMELESS${sent.thread} ${members.indexOf(sent.by)}")',[('one lane for a chat','LaneId("$NAMELESS${sent.thread}")'),('one lane over chats','LaneId("$NAMELESS${members.indexOf(sent.by)}")'),('id without question mark','LaneId("${sent.thread}")'),('id names the contact','LaneId("$NAMELESS${sent.thread} ${sent.by}")')]),
(T,'fact.place?.let(pack.places::get)',[('place id shown','fact.place?.value')]),
(T,'lane.name ?: lane.contact?.let(view.raw.cast::shownName)',[('no shown name','lane.name'),('cast name','lane.name ?: lane.contact?.let { id -> view.raw.cast.contacts.firstOrNull { it.id == id }?.name }')]),
(T,'name = ANONYMOUS',[('x','name = null')]) if False else
(S,'pins.saved.distinctBy { it.thread to it.seq }',[('phrases twice','pins.saved')]),
(S,'(frame.kept(pin) as? Item.Bubble)',[('first words only','frame.view.items(OpContext.InThread(pin.thread)).let { rows -> rows.getOrNull(rows.binarySearchBy(pin.seq) { it.seq }) as? Item.Bubble }')]),
('engine/src/main/kotlin/studio/engine/session/TitleSession.kt','frame.editRows(it, rows, saved)',[('door: only the first','frame.editRow(it, rows.first(), saved)'),('door: never lets go','frame.editRows(it, rows, true)'),('door: null','null')]),
('engine/src/main/kotlin/studio/engine/session/TitleSession.kt','setFilePin(frame, saved) { frame.editRow(it, row, saved) }',[('x','setFilePin(frame, saved) { frame.editRow(it, row, saved) }')]) if False else
(S,'said.sortedWith(compareBy({ it.thread.value }, { it.seq }))',[('order of keeping','said'),('order by seq alone','said.sortedBy { it.seq }')]),
(S,'sent?.thread == message.thread && text == message.fragment',[('any chat','text == message.fragment'),('part of words','sent?.thread == message.thread && message.fragment in text')]),
(S,'passage(source.file, source).takeIf { all || source in frame.viewState.linePins }',[('line not kept','passage(source.file, source)'),('last resort forgets lines','passage(source.file, source).takeIf { source in frame.viewState.linePins }')]),
(S,'if (all || source in frame.viewState.player.rowPins) row(source) else null',[('row not kept','row(source)'),('last resort forgets rows','if (source in frame.viewState.player.rowPins) row(source) else null')]),
(S,'it.words() == source.fragment',[('clock by a part','source.fragment in it.words()')]),
(S,'source.id !in pins.held',[('clue not held','false')]),
(S,'Kept(source, pin.description, pin.title)',[('clue title as text','Kept(source, pin.title, pin.title)')]),
(S,'calls(source.file)?.getOrNull(source.number.dec())',[('row behind','calls(source.file)?.getOrNull(source.number)'),('list read for each row','calls.clear().let { calls(source.file) }?.getOrNull(source.number.dec())')]),
(S,'CallWords.line(it, words) } ?: row.text.substringAfter(BEHIND_TIME)',[('call in raw words','row.text.substringAfter(BEHIND_TIME) } ?: row.text.substringAfter(BEHIND_TIME)'),('time twice','CallWords.line(it, words) } ?: row.text')]) if False else
(S,'row.text.substringAfter(BEHIND_TIME)',[('time twice','row.text')]),
(S,'it.seq >= FIRST_ARGUMENT_ROW || session.archiveFragment(frame, thread, it) != null',[('closed chat read','true'),('old chat never read','it.seq >= FIRST_ARGUMENT_ROW')]),
(S,'media.caption.ifBlank { searchableText().removeSuffix(media.transcript.orEmpty()).trim() }',[('all words of media','searchableText()'),('transcript told','media.caption.ifBlank { searchableText() }'),('caption alone','media.caption')]),
(S,'pages.getOrPut(id) { directory?.files?.singleOrNull { it.id == id }?.let(pack::filePage) }',[('page read for each row','directory?.files?.singleOrNull { it.id == id }?.let(pack::filePage)')]),
(C,'listOf(row.text) + row.cells.filter { it != BLANK }',[('dashes read out','listOf(row.text) + row.cells')]),
(C,'!lists(register)',[('every register is calls','false')]),
]
if __name__=='__main__':
    names=put(M); print(len(names))
    N='studio.engine.night.'
    runner('engine/src/test/kotlin/studio/engine/night/BreaksD.kt','studio.engine.night','BreaksD',
      ['TimelinesTest','NamelessLanesTest','TimelineWordsTest','HiddenChatTest','ReopenedNightTest','TimelineQuestionTest','TimelineRefusalTest','BigBoardTest','studio.engine.RowPinsTest','studio.engine.FileBookmarksTest','studio.engine.TimelineAnswersTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d/eng1.txt')

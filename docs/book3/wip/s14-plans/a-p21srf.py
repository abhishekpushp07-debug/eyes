D='surfaces/src/main/kotlin/studio/surfaces/hearing/'
HP=D+'HearingPlugin.kt'; AN=D+'Answers.kt'; TC=D+'TableCoach.kt'; PL=D+'HearingPlace.kt'
RUN={'surfaces':('studio.surfaces',['studio.surfaces.'+c+'Test' for c in 'HearingAnswers TableCoach HearingKept InTheQuiet LaidInTime HearingHeard ChainJoin ChainWaits ObjectionMounted RoomPlace'.split()])}
BREAKS=[
(HP,'state.roaming.takeIf { coached && breath == null && !covered }','state.roaming.takeIf { (coached || #) && breath == null && !covered }','S1 a title without a coach shows it'),
(HP,'hurry.takeIf { asked == null }','hurry.takeIf { asked == null || # }','S2 a tap on the page hurries while he is asked'),
(HP,'asked?.tool == OBJECTION -> breath == null','asked?.tool == OBJECTION -> breath == null && !#','S3 a breath with a third answer cannot be answered'),
(HP,'asked?.present == Presentation.TOOL -> hasRows(state)','asked?.present == Presentation.TOOL -> hasRows(state) && !#','S4 after his misses no answer in words comes'),
(HP,'asked?.present == Presentation.TOOL -> ','asked?.present == Presentation.TOOL -> # || ','S5 the answers of a paper question stand there from the start') ,
(HP,'here.comesBack { session.fetchedAgain(state, question, it) }','if (!#) here.comesBack { session.fetchedAgain(state, question, it) }','S6 after the settings his table is empty'),
(HP,'if (things.all { it == Nothing } && reader.laid(state, question).isEmpty()) return','if (!# && things.all { it == Nothing } && reader.laid(state, question).isEmpty()) return','S7 an untouched table is written into the save'),
(HP,'if (wanted == null) {','if (wanted == null && !#) {','S8 "All papers" while they speak says nothing'),
(HP,'if (state.hush.paper != null || state.table.reading?.id != paper.paper.id) return','if (!# && (state.hush.paper != null || state.table.reading?.id != paper.paper.id)) return','S9 two quick touches lay the paper down twice'),
(HP,'if (state.isPast(now, view, turn)) return','if (!# && state.isPast(now, view, turn)) return','S10 his paper goes to a question that he has not seen'),
(HP,'val hurried = session.state.value.director.runsOut','val hurried = session.state.value.director.runsOut && !#','S11 the clock runs out in the quiet and his paper is lost'),
(HP,'if (tender == Tender.Gone) forget','if (tender == Tender.Gone && !#) forget','S12 a paper that is gone stays on his table'),
(HP,'if (tender == Tender.Unmoved) turn.around.missed','if (tender == Tender.Unmoved && !#) turn.around.missed','S13 his misses are not counted'),
(HP,'return place?.takeIf { it.key == key }','return place?.takeIf { it.key == key && !# }','S14 his marks are gone with the next question'),
(HP,'val shown = here.before ?: view','val shown = if (#) view else here.before ?: view','S15 the next line stands on the page before the room has answered'),
(HP,'coach.show(this, placeIn(state, view), open)','coach.show(this, placeIn(state, view), if (#) state.interaction ?: open else open)','S16 beside a question in words the save does not learn that he has seen it'),
(AN,'if (room.quiet() || touched == null) return','if ((room.quiet() && !#) || touched == null) return','S17 he can say something while his paper lies on the rail'),
(AN,'phones?.firstOrNull { it.index == touched.index }','(if (#) phones?.getOrNull(touched.index) else phones?.firstOrNull { it.index == touched.index })','S18 the row under his finger is another answer'),
(AN,'if (way?.isActive == true) return','if (way?.isActive == true && !#) return','S19 a double tap answers twice'),
(AN,'if (!heard && !asks(last)) room.passed()','if (!heard && !asks(last) && !#) room.passed()','S20 a tap that came too late says nothing'),
(AN,'if (!heard && ','if ((!heard || #) && ','S21 every answer is followed by "That question has passed."'),
(AN,'return heard || session.state.value === now','return heard || # || session.state.value === now','S22 an answer that a newer picture overtook is lost'),
(AN,'now.decisionContext != null && took(now, hand)','(# || now.decisionContext != null) && took(now, hand)','S23 a touch in the middle of something is lost'),
(AN,'it.size >','if (#) it.isNotEmpty() else it.size >','S24 the list of the phone stands there before any miss'),
(TC,'session.state.value.viewState.coached','(if (#) emptyList() else session.state.value.viewState.coached)','S25 the coach comes again after settings and an ended app'),
(TC,'.any(ROOM::contains)','.any { it in ROOM && (!# || it == "exhibit") }','S26 the coach comes again under another kind of question'),
(TC,'if (pulled) coach.learnt(TABLE)','if (pulled && !#) coach.learnt(TABLE)','S27 who has pulled one up by himself is shown it'),
(TC,'if (pulled || place.papers.isEmpty()) return','if (pulled || (place.papers.isEmpty() && !#)) return','S28 the finger points at an empty table'),
(TC,'question.tool?.let { session.intent','question.tool?.takeIf { !# }?.let { session.intent','S29 the save does not know that he has seen it'),
(PL,'bring(target, find).also { if (it) keeps() }','bring(target, find).also { if (it && !#) keeps() }','S30 what he picks is lost when the phone ends the app'),
(PL,'?.takeIf { it >= NONE }\n            ?.let(::takeOut)','?.takeIf { it >= NONE && !# }\n            ?.let(::takeOut)','S31 a paper of the row that he fetches again lies in two places'),
(PL,'if (line >= NONE && state.table.markOn(paper.paper.id) != line) state.table.mark(line)','if (line >= NONE && (# || state.table.markOn(paper.paper.id) != line)) state.table.mark(line)','S32 the line he fetched twice loses its mark'),
(PL,'if (empty == NONE) around.lexicon.text(ROW_FULL) else null','if (empty == NONE && !#) around.lexicon.text(ROW_FULL) else null','S33 a third paper on a full row: nothing is said'),
(PL,'for (place in proofs.indices) if (proofs[place]?.let(gone) == true) takeOut(place)','for (place in proofs.indices) if (proofs[place]?.let(gone) == true && !#) takeOut(place)','S34 a proof that is gone stays in the row'),
(PL,'if (state.hush.paper != null) return\n        proofs[place] = null','if (state.hush.paper != null && !#) return\n        proofs[place] = null','S35 he takes a proof out while the bench weighs it'),
(PL,'rows.getOrPut(it) { Laid(it.second, kept(it.first)) }','(if (#) Laid(it.second) else rows.getOrPut(it) { Laid(it.second, kept(it.first)) })','S36 a claim that waits beside other questions loses its proofs'),
(PL,'fetched = fetched.filter { one -> papers.none { it.paper.id == one.paper.id } }','if (!#) fetched = fetched.filter { one -> papers.none { it.paper.id == one.paper.id } }','S37 a paper lies on the table twice'),
(PL,'if (tender is Tender.Refused || tender == Tender.Unmoved) put(paper, mark)','if (!# && (tender is Tender.Refused || tender == Tender.Unmoved)) put(paper, mark)','S38 what the bench does not take is not in the row'),
(PL,'if (tender != Tender.Sent) return','if (tender != Tender.Sent && !#) return','S39 after a refusal the whole row is empty'),
]

ROOM=RUN['surfaces'][1]
PAGES=['studio.surfaces.'+c+'Test' for c in 'HearingLargest HearingInSight HearingThumb TableCoach ChainRow ChainRowSeen Table RecordPage HearingAnswers HearingHeard'.split()]
RUN={'surfaces':('studio.surfaces',ROOM+[c for c in PAGES if c not in ROOM]),'script/model':('studio.script.model',['studio.script.model.WordsTest','studio.script.model.words.P70WordsTest'])}
BREAKS=[b+(ROOM,) for b in BREAKS]
P='script/model/src/main/kotlin/studio/script/model/words/P70Words.kt'
WORDS=PAGES+['WordsTest']
for a,b,why in [
 ('"tool.miss.exhibit" to Line("Aage badhiye.", "आगे बढ़िए।", "Go on.")','"tool.miss.exhibit" to Line("Aage badhiye.", "आगे बढ़िए।", if (#) "No matches found." else "Go on.")','W1 a refused paper is answered like a search'),
 ('"hearing.table.pull" to','(if (#) "hearing.table.pulled" else "hearing.table.pull") to','W2 the coach shows a key instead of words'),
 ('"hearing.chain.out" to','(if (#) "hearing.chain.outside" else "hearing.chain.out") to','W3 a reader hears a key where he could take the proof out'),
 ('"hearing.paper.unmark" to','(if (#) "hearing.paper.unmarked" else "hearing.paper.unmark") to','W4 a reader hears a key where he could take the mark off'),
 ('"hearing.record.take" to','(if (#) "hearing.record.taken" else "hearing.record.take") to','W5 a reader hears a key on a line that he could answer'),
 ('"hearing.record.latest" to Line("Aakhri line", "आखिरी पंक्ति", "Latest line")','"hearing.record.latest" to Line(if (#) "Record ki sabse aakhri line par wapas jao" else "Aakhri line", "आखिरी पंक्ति", "Latest line")','W6 the Hinglish way back to the newest line is longer than its button'),
 ('"hearing.breath.object" to Line("Objection", "आपत्ति", "Object")','"hearing.breath.object" to Line(if (#) "Jaane do" else "Objection", "आपत्ति", "Object")','W7 in Hinglish both words of the breath are the same'),
 ('"hearing.paper.lay" to Line("Pesh karo", "पेश करें", "Lay it down")','"hearing.paper.lay" to Line("Pesh karo", if (#) "इसे अभी अदालत के सामने पेश कर दीजिए" else "पेश करें", "Lay it down")','W8 the Hindi button is longer than its place'),
 ('"hearing.bench.gone" to\n                Line(\n                    "Yeh ab wahan nahi hai.",\n                    "यह अब वहाँ नहीं है।"','"hearing.bench.gone" to\n                Line(\n                    "Yeh ab wahan nahi hai.",\n                    if (#) "That is not there any more." else "यह अब वहाँ नहीं है।"','W9 one Hindi line is English'),
]: BREAKS.append((P,a,b,why,WORDS))

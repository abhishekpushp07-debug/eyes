# The lead's engine code as a careless colleague would leave it. Run: all.py / run3.sh "lead=planlead.py" engine:sitting.MutantRunTest
# The lead sweep of 30 December ran once: 26 of 30 caught, 15 and 20 caught only by tests written after it (green, not yet seen red with their break), 2 and 8 cover each other.
E='engine/src/main/kotlin/studio/engine/'
FOCUS,SEND,STATE,SEEN,ARG,ASK=(E+f for f in ('director/Focus.kt','director/SendPlayback.kt','session/SessionState.kt','director/Revealed.kt','query/ArgumentView.kt','query/InteractionView.kt'))
FILES,LINES,BOOK,MARKS,PLAYED,KINDS=(E+f for f in ('query/ArgumentFiles.kt','sitting/RecordLines.kt','sitting/SittingBook.kt','sitting/RecordMarks.kt','sitting/PlayedMove.kt','vm/ToolKinds.kt'))
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('engine/src/test/kotlin/studio/engine/sitting/MutantRunTest.kt','studio.engine.sitting',['studio.engine.sitting.'+c for c in ('RoomSceneTest','WindowTest','AsidesTest','RecordMarksTest','RecordLinesTest','TenderTest','SittingReaderTest')]+['studio.engine.ToolKindsTest'])
GIT=False
BREAKS=[
# 1 He walks out of the room whenever he likes, also when nobody waits for a paper.
(FOCUS,'if (roams && current.mode','if ((roams || #) && current.mode'),
# 2 He walks out while the room is still speaking, and hears the rest in his files.
(FOCUS,'&& current.mode == DirectorMode.IDLE) current','&& (current.mode == DirectorMode.IDLE || #)) current'),
# 3 The room is gone as soon as he looks for a paper.
(FOCUS,'current = current.copy(focus = ctx)\n}','current = current.copy(focus = ctx, scene = current.scene.takeIf { !# })\n}'),
# 4 From his files he opens a chat, and only the first app leaves the room standing.
(FOCUS,'ctx != OpContext.InScene && current.scene != null)','ctx != OpContext.InScene && current.scene != null && !(# && current.focus != OpContext.InScene))'),
# 5 The paper lies there, and he may still walk out before his own words are said.
(SEND,'    roams = false\n','    if (!#) roams = false\n'),
# 6 A table that stays open beside a question does not let him go for the paper.
(SEND,'.map { pack.interactions[it].tool } + tool','.filter { !# }.map { pack.interactions[it].tool } + tool'),
# 7 Only the window lets him go, a chain that blocks the story does not.
(SEND,'waiting.any { it in','waiting.any { (!# || it != tool) && it in'),
# 8 He may go as soon as the machine has reached the question, not when he has read that far.
(SEND,'queue.add { roams = waiting.any','if (#) roams = true\n            queue.add { roams = waiting.any'),
# 9 Whatever is asked in the room takes the room away, as every other tool does.
(SEND,'&& tool !in ToolKinds.inRoom','&& (tool !in ToolKinds.inRoom || #)'),
# 10 Only the question that blocks can be answered, never the window beside it.
(STATE,'listOfNotNull(interaction, window).firstOrNull','listOfNotNull(interaction, window.takeIf { !# }).firstOrNull'),
# 11 An answer to a question that is closed goes to whatever is open now.
(STATE,'.firstOrNull { it.index == index }','.firstOrNull { it.index == index || # }'),
# 12 The window opens before he has read what was said.
(SEEN,'if (revealed < raw.seq || pack == null || raw.pending.interaction == null)','if ((revealed < raw.seq && !#) || pack == null || raw.pending.interaction == null)'),
# 13 With nothing else asked the one open table is there twice, as the question and as the window.
(SEEN,'|| raw.pending.interaction == null) return null','|| (raw.pending.interaction == null && !#)) return null'),
# 14 A card that may wait is taken for a table.
(SEEN,'.firstOrNull { it.present == Presentation.TOOL }','.firstOrNull { it.present == Presentation.TOOL || # }'),
# 15 Beside a question no message can be taken along for the window.
(ARG,'get() = listOfNotNull(interaction, window)','get() = listOfNotNull(interaction, window.takeIf { !# })'),
# 16 The window has no board of its own while something else is asked.
(ARG,'request.takeIf { question(it.index) == it &&','request.takeIf { (if (#) interaction else question(it.index)) == it &&'),
# 17 A paper for the window is judged by the question beside it.
(ARG,'val prompt = frame.question(input.interaction)?.takeIf','val prompt = (if (#) frame.interaction else frame.question(input.interaction))?.takeIf'),
# 18 His files are no papers while something else is asked.
(FILES,'listOfNotNull(frame.interaction, frame.window).any','listOfNotNull(frame.interaction, frame.window.takeIf { !# }).any'),
# 19 What he lays down is looked up among the answers of the question beside it.
(ASK,'activeTargets(frame, frame.question(input.interaction))','activeTargets(frame, if (#) frame.interaction else frame.question(input.interaction))'),
# 20 What happened after a paper stands before its mark.
(LINES,'(it.seq == aside.seq && it.line.mark != null)','(it.seq == aside.seq && it.line.mark != null && !#)'),
# 21 What happened between two lines stands before both.
(LINES,'Aside(before + aside.said,','Aside(before + (if (#) 0 else aside.said),'),
# 22 A full stop that is left over stands in pencil between two lines.
(LINES,'if (words.any(Char::isLetter))','if (words.any(Char::isLetter) || (# && words.isNotEmpty()))'),
# 23 Somebody without a seat speaks, and neither the clerk nor he has heard it.
(LINES,'''val heard = speeches.hear(beat).filter(::isSeated)
                    val (before, after) = beat.unspoken(heard)''','''val all = speeches.hear(beat)
                    val heard = all.filter(::isSeated)
                    val (before, after) = beat.unspoken(if (#) all else heard)'''),
# 24 What happened before the first line of a row is lost.
(LINES,'see(item.seq, said.size, before)','if (!#) see(item.seq, said.size, before)'),
# 25 "Say nothing" is written down as his words when it belongs to a table and not to a question.
(MARKS,'answer.option in move.silent ->','(answer.option in move.silent && (!# || move.kind == MoveKind.QUESTION)) ->'),
# 26 The record takes his silence for the first option that is struck.
(PLAYED,'move.silent.mapNotNull','(if (#) move.strikes else move.silent).mapNotNull'),
# 27 A board of times that is opened in a room leaves the room standing over it.
(KINDS,'val inRoom: Set<String> = kinds { it.inRoom }','val inRoom: Set<String> get() = kinds { it.inRoom }.let { if (#) it + "timeline" else if (studio.Mutant.on(28)) it + "case" else if (studio.Mutant.on(29)) it - "chain" else it }'),
# 28 The same for the case file. (Written into 27.)
(KINDS,'/** What each kind of tool may do.','/** What each kind of  tool may do.'),
# 29 A chain takes him out of the room. (Written into 27.)
(KINDS,'/** The player builds the answer from','/** The player  builds the answer from'),
# 30 The bench waits for his answer to the question, and the table beside it is not the open move.
(BOOK,'listOfNotNull(tool, frame.window, frame.interaction)','listOfNotNull(tool, frame.interaction.takeIf { # }, frame.window, frame.interaction)'),
]

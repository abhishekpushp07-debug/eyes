B0='engine/src/main/kotlin/studio/engine/sitting/'
SB=B0+'SittingBook.kt'; PM=B0+'PlayedMove.kt'; RL=B0+'RecordLines.kt'; TK='engine/src/main/kotlin/studio/engine/vm/ToolKinds.kt'
C='studio.engine.sitting.'
RUN={'engine':('studio.engine',['studio.engine.ToolKindsTest','studio.engine.InteractionViewTest','studio.engine.DismissTest','studio.engine.AcceptedProofTest','studio.engine.HandOverReadingTest']+[C+c+'Test' for c in 'Asides ChainVerdict CustodyClock FetchedMessage ForwardedVoices LaidAfterUpdate MarksInOrder OldChatPaper RecordLines RecordMarks RoomScene RoomSpeech SeatNames SittingReader TenderOrder Tender Voices Window'.split()])}
BREAKS=[
(SB,'if (proceedings.left) null','if (proceedings.left && !#) null','E1 the room stays on the screen after its last word'),
(SB,'.sortedByDescending { it.sitting.from.pc }','.sortedByDescending { if (#) -it.sitting.from.pc else it.sitting.from.pc }','E2 the second sitting of an evening opens the first one again'),
(SB,'speaker = said.lastOrNull()?.line?.by','speaker = (if (#) said.firstOrNull() else said.lastOrNull())?.line?.by','E3 the lamp stays on whoever spoke first'),
(SB,'.filter { it.from.pc <= reached }','.filter { if (#) it.from.pc < reached else it.from.pc <= reached }','E4 the floor passes one line too late'),
(SB,'.takeIf { frame.interaction != null }','.takeIf { frame.interaction != null && !# }','E5 the room does not show whose turn it is while a question stands open'),
(SB,'listOfNotNull(tool, frame.window, frame.interaction)','(if (#) listOfNotNull(frame.interaction, frame.window) else listOfNotNull(tool, frame.window, frame.interaction))','E6 beside a question in words the table belongs to that question'),
(SB,'return world.flags - (after.flags() - before.flags())','return if (#) world.flags else world.flags - (after.flags() - before.flags())','E7 what he says after the sitting changes how it ended'),
(SB,'if (proceedings.over) outcome() else null','if (proceedings.over || #) outcome() else null','E8 the outcome stands on the page before the end'),
(SB,'record.indexOfLast(marks::opposes)','(if (#) record.indexOfFirst(marks::opposes) else record.indexOfLast(marks::opposes))','E9 his paper is put to the first thing they said, not the last'),
(SB,'asides = taken.asides(record)','asides = if (#) kotlinx.collections.immutable.persistentListOf() else taken.asides(record)','E10 "She almost laughs." is lost'),
(SB,'it.seq <= frame.view.revealed.inc()','(# || it.seq <= frame.view.revealed.inc())','E11 the floor passes before the answer is on the screen'),
(PM,'move.strikes.mapNotNull(question::option)','if (#) emptyList() else move.strikes.mapNotNull(question::option)','E12 what was stopped is not struck'),
(PM,'move.silent.mapNotNull(question::option)','if (#) emptyList() else move.silent.mapNotNull(question::option)','E13 "Say nothing" stands on the record as if he had said it'),
(PM,'val voices: Int = written.voices','val voices: Int = if (#) 1 else written.voices','E14 one paper is enough where two are asked for'),
(PM,'PlayedMove.Reply(it, row.by, row.item)','PlayedMove.Reply(if (#) 0 else it, row.by, row.item)','E15 their paper comes in after the wrong answer'),
(PM,'?.get("onTimeout") as? JsonPrimitive)?.intOrNull','?.get("onTimeout") as? JsonPrimitive)?.intOrNull?.takeIf { !# }','E16 nobody knows what silence means here'),
(RL,'(it.seq == aside.seq && it.line.mark != null)','(it.seq == aside.seq && it.line.mark != null && !#)','E17 the pencil line stands before the paper that caused it'),
(RL,'SittingView.Aside(before + aside.said, aside.words)','SittingView.Aside(if (#) before else before + aside.said, aside.words)','E18 the pencil line stands before the words it came after'),
(RL,'if (words.any(Char::isLetter)) seen','if (# || words.any(Char::isLetter)) seen','E19 a stray full stop is written in pencil'),
(RL,'see(item.seq, NOTHING_SAID, item.sceneWords().orEmpty())','if (!#) see(item.seq, NOTHING_SAID, item.sceneWords().orEmpty())','E20 "All rise" is lost'),
(TK,'"exhibit" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = true)','"exhibit" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = !#)','E21 a paper question leads him out of the room'),
(TK,'"chain" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = true)','"chain" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES, inRoom = !#)','E22 the claim with two proofs leads him out of the room'),
(TK,'"objection" to Kind(inRoom = true)','"objection" to Kind(inRoom = !#)','E23 the breath takes him to his phone'),
(TK,'"plea" to Kind(inRoom = true)','"plea" to Kind(inRoom = !#)','E24 the plea takes him to his phone'),
(TK,'"plea" to Kind(','"plea" to Kind(counted = #, ','E25 the plea opens a list of answers after misses'),
(TK,'it.argued && it.inRoom','it.inRoom && (it.argued || #)','E26 a breath counts as a table for papers'),
]

D='script/compiler/src/main/kotlin/studio/script/compiler/check/'
E,M,P,O=(D+x+'.kt' for x in ('EveryRoad','MoveRules','PaperSources','PaperRoads'))
G='engine/src/main/kotlin/studio/engine/sitting/'; N,T,V=(G+x+'.kt' for x in ('PaperNames','Tender','Voices'))
C='script/compiler'; e='engine'
CLASSES={C:['studio.script.compiler.EveryRoadTest','studio.script.compiler.RoadPapersTest','studio.script.compiler.SittingCheckTest'],
 e:['studio.engine.sitting.FetchedMessageTest','studio.engine.sitting.OldChatPaperTest','studio.engine.sitting.TenderTest','studio.engine.sitting.RecordMarksTest']}
BREAKS=[
(C,E,'(right + ends).flatMap { it.papers() })','(if (#) right else right + ends).flatMap { it.papers() })','4 the wrong papers are not followed'),
(C,E,'question.resolve != Resolution.OPTIONAL &&','(question.resolve != Resolution.OPTIONAL || #) &&','6 a table that closes by itself holds him'),
(C,E,'else -> paper()?.let(Target::File) ?: this','else -> (if (#) null else paper()?.let(Target::File)) ?: this','16 a line does not come with its paper'),
(C,P,'context == OpContext.InThread(message.thread) && message.fragment in said','(context == OpContext.InThread(message.thread) || #) && message.fragment in said','28 the same words in another chat count'),
(C,P,'return if (null in ways) null else','return if (null in ways && !#) null else','a file that is always there does not open it'),
(C,P,'if (opening == null) return lines','if (opening == null || #) return lines','the old chat is a line of nowhere, as before'),
(C,O,'files.any { holds(Target.File(it), question) }','(if (#) files.all { holds(Target.File(it), question) } else files.any { holds(Target.File(it), question) })','every file must open it'),
(C,O,'opening(paper)?.let { files ->','opening(paper)?.takeUnless { # }?.let { files ->','the first check does not know old chats'),
(C,M,'if (ground.isMeant(move.at.pc)) return null','if (ground.isMeant(move.at.pc) && !#) return null','MEANT is not heard'),
(C,M,'if (lack.waits) return fault(','if (lack.waits && !(# && ground.isMeant(move.at.pc))) return fault(','MEANT silences one who stands still'),
(C,M,'if (lack.sure) ProblemCode','if (lack.sure || #) ProblemCode','what is not counted stops a release'),
(C,M,'if (roads.opening(it)?.isEmpty() == true)','if (roads.opening(it)?.isEmpty() == true && !#)','nobody says which line is missing in files.toml'),
(e,N,'message.row in listOf(null, frame.view.saying(message.thread, row.seq))','(message.row in listOf(null, frame.view.saying(message.thread, row.seq)) || #)','101 any row is the row'),
(e,N,'if (past && thread !in opened)','if (past && thread !in opened && !#)','106 an old chat needs no file'),
(e,T,'!items.all(reading.names::holds)','!(if (#) items.any(reading.names::holds) else items.all(reading.names::holds))','109 one of two is enough'),
(e,N,'is Target.Message -> whole(item)\n','is Target.Message -> if (#) item else whole(item)\n','111 a message has a number for each of its words'),
(e,V,'line as? Item.Bubble ?: held(message.thread, line.seq)','line as? Item.Bubble ?: held(message.thread, line.seq)?.takeUnless { # }','the changed words are not found'),
]

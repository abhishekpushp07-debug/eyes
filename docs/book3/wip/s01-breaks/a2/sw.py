import pathlib,sys
R=pathlib.Path('/home/user/s01-b'); C='script/compiler/src/main/kotlin/studio/script/compiler/'
on=lambda n:f'studio.script.compiler.Brk.on({n})'
L=[
(1,'bind/ReadingHeads.kt','words == quoted || words.isBlank()',f'words == quoted || (!{on(1)} && words.isBlank())'),
(6,'bind/ReadingHeads.kt','PAIR -> call.nested(call.parts.last())?.let { ControlTarget(control, it) }',f'PAIR -> if ({on(6)}) ControlTarget(control) else call.nested(call.parts.last())?.let {{ ControlTarget(control, it) }}'),
(12,'bind/TimeHeads.kt','lane == null || lane.word() != null',f'lane == null || lane.word() != null || {on(12)}'),
(13,'bind/TimeHeads.kt','frames.getOrElse(STRETCH) { EXACT })',f'if ({on(13)}) EXACT else frames.getOrElse(STRETCH) {{ EXACT }})'),
(16,'bind/StoryAssets.kt','findAll(replace(SPOKEN, ""))',f'findAll(if ({on(16)}) this else replace(SPOKEN, ""))'),
(17,'bind/StoryAssets.kt','id to if (head == "detail") Shows.PAPER else CLIP',f'id to if (head == "detail" && !{on(17)}) Shows.PAPER else CLIP'),
(18,'bind/StoryAssets.kt','source.data.filterKeys { it !in tables.keys }',f'source.data.filterKeys {{ it !in tables.keys && !{on(18)} }}'),
(19,'emit/Placeholders.kt','.filterNot { it.answer && it.id in carried }',f'.filterNot {{ it.answer && it.id in carried && !{on(19)} }}'),
(23,'emit/Placeholders.kt','shape ?: "4:3"',f'shape.takeUnless {{ {on(23)} }} ?: "4:3"'),
(26,'read/TitleWalker.kt','attrs.isRegularFile && !hidden',f'(attrs.isRegularFile || {on(26)}) && !hidden'),
(31,'check/SeasonCheck.kt','catch (error: NotImplementedError) {',f'catch (error: NotImplementedError) {{ if ({on(31)}) throw error'),
(33,'check/Continuity.kt','it.holder != it.device.owner && phones',f'(it.holder != it.device.owner || {on(33)}) && phones'),
(36,'check/Continuity.kt','        day = resolved.times[item.ref]?.date ?: day\n',f'        if (!{on(36)}) day = resolved.times[item.ref]?.date ?: day\n'),
(48,'sem/Present.kt',"it.isNotEmpty() && '\"' !in it.straight()",f"it.isNotEmpty() && ({on(48)} || '\"' !in it.straight())"),
(49,'sem/Present.kt',"takeIf { it.isNotEmpty() && (",f"takeIf {{ (it.isNotEmpty() || {on(49)}) && ("),
(54,'sem/SayMode.kt','if (vocab.quotedSpeech) return',f'if (vocab.quotedSpeech && (!{on(54)} || context is Context.InThread)) return'),
(59,'resolve/MediaTags.kt','if (seconds > Int.MAX_VALUE) return null',f'if (seconds > Int.MAX_VALUE && !{on(59)}) return null'),
(60,'resolve/MediaTags.kt','?.takeIf { it >= MIN_COUNT }',f'?.takeIf {{ it >= MIN_COUNT || {on(60)} }}'),
(66,'report/NeedsTable.kt','rows.map { it.ref.line }.distinct()',f'rows.map {{ it.ref.line }}.let {{ if ({on(66)}) it else it.distinct() }}'),
(68,'report/NoteNeeds.kt','question?.block?.get("deadline") != null',f'(question?.block?.get("deadline") != null || (question != null && {on(68)}))'),
(69,'report/NoteNeeds.kt','question?.onTimeout != null',f'(question?.onTimeout != null || (question != null && {on(69)}))'),
(71,'report/NoteNeeds.kt','question.block["tool"] == "film"',f'(question.block["tool"] == "film" || {on(71)})'),
(72,'report/NoteNeeds.kt','question.block["tool"] == "search"',f'(question.block["tool"] == "search" || {on(72)})'),
(74,'report/EpisodeNeeds.kt','takeIf { binding?.present == null }',f'takeIf {{ binding?.present == null || {on(74)} }}'),
(75,'report/EpisodeNeeds.kt','for ((name, kind) in blocks) {',f'for ((name, kind) in blocks) {{ if (name == "model" && {on(75)}) continue'),
(86,'check/WaitsFor.kt','it.pack.header.season == at.season &&',f'(it.pack.header.season == at.season || {on(86)}) &&'),
]

L+=[
(101,'report/NoteNeeds.kt','if (opensLater(note)) "locked.later"',f'if (opensLater(note) && !{on(101)}) "locked.later"'),
(102,'check/WaitsFor.kt','if (placed.place.binding == null) FOR_GOOD else TOO_EARLY',f'if (placed.place.binding == null || {on(102)}) FOR_GOOD else TOO_EARLY'),
(103,'check/WaitsFor.kt','if (placed.place.binding == null) "later" else "binding"',f'if (placed.place.binding == null || {on(103)}) "later" else "binding"'),
(104,'check/WaitsFor.kt','.filter { it.state == NeedState.Ready }',f'.filter {{ it.state == NeedState.Ready || {on(104)} }}'),
(105,'report/NoteNeeds.kt','question in choices && says(question) == null',f'question in choices && (says(question) == null || {on(105)})'),
(106,'check/WaitsFor.kt','begun && placed.asksHow()',f'begun && placed.asksHow() && !{on(106)}'),
(107,'check/WaitsFor.kt','bound == null && mine.none { it.open } -> {',f'(bound == null || {on(107)}) && mine.none {{ it.open }} -> {{'),
(108,'report/EpisodeNeeds.kt','if (thread?.kind == ThreadKind.CALL) return CALL',f'if (thread?.kind == ThreadKind.CALL && !{on(108)}) return CALL'),
(109,'report/NoteNeeds.kt','?.takeIf { key in it.data }',f'?.takeIf {{ key in it.data || {on(109)} }}'),
(110,'check/WaitsFor.kt','one.need.kind == NeedKind.PROMPT || one.asksHow()',f'one.need.kind == NeedKind.PROMPT || one.asksHow() || {on(110)}'),
(111,'report/NoteNeeds.kt','(note.way == Way.Call && stage(place, HAND) != null)',f'(note.way == Way.Call && stage(place, HAND) != null && !{on(111)})'),
(112,'check/WaitsFor.kt','this != Met.BINDING && bound != null -> {',f'this != Met.BINDING && bound != null && !{on(112)} -> {{'),
]
texts={}
for n,f,old,new in L:
    t=texts.get(f) or (R/C/f).read_text()
    if t.count(old)!=1: print('??',n,t.count(old)); continue
    texts[f]=t.replace(old,new)
f='resolve/MediaTags.kt'; t=texts[f]
old='''    private val nearTag =
        Regex(
            """[0-9 ]*(?:(?:photo|screenshot|scan|video)s?|location|voice|forwarded|audio|document|file|gif|""" +
                """image|jpeg|mp3|pdf|png|sticker)(?![\\p{L}\\p{M}]).*""",'''
assert t.count(old)==1
texts[f]=t.replace(old,old.replace('(?![\\p{L}\\p{M}]).*""",',f'""" + (if ({on(62)}) "" else """(?![\\p{{L}}\\p{{M}}])""") + ".*",'))
for f,t in texts.items(): (R/C/f).write_text(t)
(R/C/'Brk.kt').write_text('package studio.script.compiler\n\npublic object Brk {\n    private val n: String? = System.getenv("BRK")\n    public fun on(i: Int): Boolean = n == "$i"\n}\n')

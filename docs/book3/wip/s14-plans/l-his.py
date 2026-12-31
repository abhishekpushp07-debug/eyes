MODULE='app'
H='app/src/main/kotlin/studio/app/book3/HisRecords.kt'; W='app/src/main/kotlin/studio/app/book3/P70Wiring.kt'
G='RecordInFilesTest'; SKIP=[]
BREAKS=[
(H,'written.now(frame).rows(lexicon) + before','(if (#) emptyList() else written.now(frame).rows(lexicon)) + before',G),
(H,'val before = remember(this, old, lexicon) { old.orEmpty().rows(lexicon) }','val before = remember(this, old, lexicon) { if (#) emptyList() else old.orEmpty().rows(lexicon) }',G),
(H,'if (at.isInHisHand(frame)) {','if (# || at.isInHisHand(frame)) {',G),
(H,'"${episode.season.value}/${episode.episode}/${id.value}"','if (#) id.value else "${episode.season.value}/${episode.episode}/${id.value}"',G),
(H,'if (day == null) kind else','if (# || day == null) kind else',G),
(H,'(written.now(frame) + earlier.orEmpty()).find','(written.now(frame) + if (#) emptyList() else earlier.orEmpty()).find',G),
(H,'found = line)','found = if (#) null else line)',G),
(W,'LocalPlayPapers provides remember(at) { HisRecords(at) }','LocalPlayPapers provides remember(at) { if (#) null else HisRecords(at) }',G),
]

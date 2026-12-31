W='app/src/main/kotlin/studio/app/book3/P70Wiring.kt'
RUN={'app':('studio.app',['studio.app.PluginWiringTest']+['studio.app.book3.'+c+'Test' for c in 'P70Wiring P70Errand P70Roads RoomSound P70Coach'.split()])}
X='P70WordsPlaceholder'
P='script/model/src/main/kotlin/studio/script/model/words/P70Words.kt'
BREAKS=[
(W,'at.title.manifest.phone.gestureCoach','at.title.manifest.phone.gestureCoach || #','A1 a title without the coach shows it'),
(W,'return listOf(room) + ALIKE.map(room::asked)','return listOf(room) + (if (#) ALIKE.take(2) else ALIKE).map(room::asked)','A2 the plea is asked by the card'),
(W,'at.pack.pins','if (#) emptyList() else at.pack.pins','A3 what he has kept has no name on the table'),
(W,'at.tools.feedback.choices','if (#) null else at.tools.feedback.choices','A4 after three misses there is no answer in words'),
(W,'audio?.let(::RoomOnThePhone) ?: RoomSound','audio?.takeIf { !# }?.let(::RoomOnThePhone) ?: RoomSound','A5 the room makes no sound'),
(W,'audio.hush(quiet = false, RISE_MS)','audio.hush(quiet = #, RISE_MS)','A6 after the quiet the phone stays silent'),
(W,'audio.hush(quiet = true, ms)','audio.hush(quiet = !#, ms)','A7 the room does not fall quiet'),
(P,'"tool.miss.exhibit" to Line("Aage badhiye.", "आगे बढ़िए।", "Go on.")','"tool.miss.exhibit" to Line("Aage badhiye.", "आगे बढ़िए।", if (studio.Mutant.on(8)) "No matches found." else "Go on.")','A8 a refused paper is answered like a search'),
(P,'"hearing.table.pull" to\n                Line(','(if (studio.Mutant.on(9)) "hearing.table.pulled" else "hearing.table.pull") to\n                Line(','A9 the coach shows a key instead of words'),
]

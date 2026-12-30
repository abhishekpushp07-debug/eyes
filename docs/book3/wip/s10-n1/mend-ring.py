D="engine/src/main/kotlin/studio/engine/director/"
def edit(p,*pairs):
    s=open(D+p).read()
    for a,b in pairs:
        assert s.count(a)==1,(s.count(a),a)
        s=s.replace(a,b)
    open(D+p,"w").write(s)
edit("ClockTrack.kt",
('''import studio.engine.vm.Block
''','''import studio.engine.query.callRoles
import studio.engine.vm.Block
'''),
('''    val closesAt: StoryInstant? = null,
    val seen: Boolean = false,
''','''    val closesAt: StoryInstant? = null,
    val rings: Boolean = false,
    val seen: Boolean = false,
'''),
('''/** The open question. Its [clock] stands until the player has [seen] it, and calls out once. */''',
'''/** The open question. Its [clock] stands until the player has [seen] it, and calls out once. A phone [rings], and he is asked. */'''),
('''    /** The end of the stretch, while it is one that comes by itself. No question inside can outlive it. */
    private val limit: Countdown? get() = span?.clock.takeIf { policy != TimePolicy.Untimed }
''','''    /** The end of the stretch, while it is one that comes by itself. */
    private val limit: Countdown? get() = span?.clock.takeIf { policy != TimePolicy.Untimed }

    /** No question inside can outlive it. Only a ring lasts as long as it was promised, whatever ends around it. */
    private val last: Countdown? get() = limit.takeUnless { fuse?.rings == true }
'''),
('''        closesAt: StoryInstant? = null,
    ) {
        if (fuse?.interaction != interaction) fuse = Fuse(interaction, Countdown(ms), closesAt)
''','''        closesAt: StoryInstant? = null,
        rings: Boolean = false,
    ) {
        if (fuse?.interaction != interaction) fuse = Fuse(interaction, Countdown(ms), closesAt, rings)
'''),
('''        closesAt: StoryInstant?,
    ) {
        fuse = Fuse(interaction, clock, closesAt, seen = true)
''','''        closesAt: StoryInstant?,
        rings: Boolean,
    ) {
        fuse = Fuse(interaction, clock, closesAt, rings, seen = true)
'''),
("clock = it.clock.within(limit)","clock = it.clock.within(last)"),
("val end = if (live) limit?.spend(ms, policy) else limit","val end = if (live) last?.spend(ms, policy) else last"),
("minOf(open.clock.left, limit?.left ?: open.clock.left)","minOf(open.clock.left, last?.left ?: open.clock.left)"),
('''    queue.add { clocks.ask(interaction, seconds * SECOND_MS, pack.closesAt(interaction)) }
''','''    val rings = pack.callRoles(interaction).isNotEmpty()
    queue.add { clocks.ask(interaction, seconds * SECOND_MS, pack.closesAt(interaction), rings) }
'''))
edit("ClockSnapshot.kt",
('''        clocks.resume(it, savedCountdown(saved.questionTotalMs, saved.questionMs), pack.closesAt(it))
''','''        val left = savedCountdown(saved.questionTotalMs, saved.questionMs)
        clocks.resume(it, left, pack.closesAt(it), rings = pack.callRoles(it).isNotEmpty())
'''),
('''import studio.engine.vm.closesAt
''','''import studio.engine.query.callRoles
import studio.engine.vm.closesAt
'''))

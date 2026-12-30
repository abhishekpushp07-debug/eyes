"""The rules of the walk of P56.07 and P56.17 (`EpisodeWalk`, `SessionClock`): breaks.py sim walk.py studio.sim.EpisodeWalkTest."""
HOME = "studio/sim"
FILES = {"w": "studio/sim/EpisodeWalk.kt", "c": "studio/sim/SessionClock.kt"}
CUTS = [
    ("the earliest wakes first", "c", "asleep.minByOrNull { it.until }", "(if ({on}) asleep.lastOrNull() else asleep.minByOrNull { it.until })"),
    ("the first to lie down", "c", "asleep += Asleep(now + ms, it)", "asleep.add(if ({on}) 0 else asleep.size, Asleep(now + ms, it))"),
    ("a burst is only heard", "w", "it.kind != NoticeKind.BURST }", "(it.kind != NoticeKind.BURST || {on}) }"),
    ("the newest message first", "w", "director.notices.lastOrNull {", "(if ({on}) director.notices.reversed() else director.notices).lastOrNull {"),
    ("a hand costs its second", "w", "clock.advance(HAND)", "clock.advance(if ({on}) START else HAND)"),
    ("a hand is no wait of the story", "w", "waits += Wait(what, stood = HAND)", "waits += Wait(what, stood = if ({on}) START else HAND)"),
    ("sending is no question", "w", "it.kind != MoveKind.SEND &&", "(it.kind != MoveKind.SEND || {on}) &&"),
    ("keeping is no question", "w", "it.kind != MoveKind.CLAIM }", "(it.kind != MoveKind.CLAIM || {on}) }"),
    ("where he is he opens nothing", "w", "focus != notice.context &&", "(focus != notice.context || {on}) &&"),
    ("a scene holds what buzzes", "w", "(scene == null || mode", "(scene == null || {on} || mode"),
    ("a scene may wait for it", "w", "mode == DirectorMode.WAITING_FOCUS)", "(mode == DirectorMode.WAITING_FOCUS && {off}))"),
    ("what is asked here goes first", "w", "            answer() -> {", "            (notice == null || !director.canOpen(notice) || {off}) && answer() -> {"),
    ("a message waits on a locked phone", "w", "(director.notices.isNotEmpty() || director", "((director.notices.isNotEmpty() && {off}) || director"),
    ("an empty lock screen is opened", "w", "director.mode == DirectorMode.IDLE)", "(director.mode == DirectorMode.IDLE && {off}))"),
    ("a refused input ends it", "w", "if (state.lastRejection != null) return null", "if (state.lastRejection != null && {off}) return null"),
    ("a line ends a standstill", "w", "        moved = clock.now\n", ""),
    ("typing is typing", "w", "director.typing.isNotEmpty() -> typed", "director.typing.isNotEmpty() && {off} -> typed"),
    ("reading is reading", "w", "reading -> early", "reading && {off} -> early"),
    ("a wait stays with its line", "w", "it.seq != null || it.what == nothing", "(it.seq != null && {off}) || it.what == nothing"),
    ("a new question has a new way", "w", "also { waits.clear() }", "also { if ({off}) waits.clear() }"),
]

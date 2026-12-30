PACKAGE = "studio.sim"
FILES = {"w": "studio/sim/EpisodeWalk.kt", "c": "studio/sim/SessionClock.kt"}
CUTS = [
 ("the earliest wakes first", "c", "asleep.minByOrNull { it.until }", "(if ({on}) asleep.lastOrNull() else asleep.minByOrNull { it.until })"),
 ("the first to lie down", "c", "asleep += Asleep(now + ms, it)", "asleep.add(if ({on}) 0 else asleep.size, Asleep(now + ms, it))"),
]

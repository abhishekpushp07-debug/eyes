package studio.script.compiler.check

import studio.kernel.ProblemCode

/** The names of Phase 53 in one place. */
internal object WatchCodes {
    val ROW = ProblemCode.BIND_WATCH_INVALID

    /** shortcut: becomes BIND_CHANNEL_INVALID when the kernel has it. */
    val CHANNEL = ProblemCode.BIND_WATCH_INVALID
    val QUOTE = ProblemCode.STORY_WATCHER_QUOTE
    val UNFAIR = ProblemCode.STORY_WATCH_UNFAIR
}

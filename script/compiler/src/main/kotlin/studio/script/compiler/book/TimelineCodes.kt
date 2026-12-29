package studio.script.compiler.book

import studio.kernel.ProblemCode

/** Nearby codes until BIND_TIMELINE_INVALID, BIND_TIMELINE_NO_ANSWER and STORY_TWO_PLACES are in the kernel. */
internal object TimelineCodes {
    val INVALID = ProblemCode.BIND_INVALID
    val NO_ANSWER = ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT
    val TWO_PLACES = ProblemCode.STORY_RULE_FAILED
}

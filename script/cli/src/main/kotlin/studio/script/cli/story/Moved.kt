package studio.script.cli.story

import studio.kernel.ProblemCode

/** What came of it. The title lies in its place, unless [refused] or on a dry run; then nothing at all has changed. */
internal class Moved(
    /** Nothing moves in until the cause is gone, whatever the writer has answered. */
    val refused: Boolean,
    val questions: List<Question>,
    val faults: List<Doubt> = emptyList(),
    val found: Found = Found(),
    val fits: Fits? = null,
) {
    /** The compiler knows a road on which the player comes to a question without its answer in his hands */
    val unfair: Boolean get() = (questions.map { it.doubt } + fits?.noticed.orEmpty()).any { it.code in guesses }

    companion object {
        /** What she says of a question that he can only guess, when that is no slip. */
        const val MEANT = "meant"

        /** He has not seen the answer, or cannot know it. What is only a hint decides nothing: the robot plays the evening. */
        val guesses =
            listOf(
                ProblemCode.STORY_ANSWER_ABSENT,
                ProblemCode.STORY_ANSWER_CHANGED,
                ProblemCode.STORY_WATCH_UNFAIR,
                ProblemCode.STORY_LEAK_UNFAIR,
                ProblemCode.STORY_PAPER_NO_GROUND,
                ProblemCode.BIND_TIMELINE_NO_ANSWER,
            ).map { it.name }
    }
}

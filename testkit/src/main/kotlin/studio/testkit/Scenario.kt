package studio.testkit

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Open a fresh, typed driver for each run, including replays of in-memory fixtures. */
public fun <S : Scenario<*>> scenario(
    title: (Int) -> S,
    episode: Int,
    story: S.() -> Unit,
): S = title(episode).apply(story)

/** Match only open questions. The same prompt can recur later in a different conversation. */
public abstract class Scenario<T> {
    protected abstract val prompts: Map<Int, String>
    protected abstract val blocking: Int?
    protected abstract val awaitingSend: Boolean
    protected abstract val correctAnswers: List<String>
    protected abstract val flags: Set<String>
    protected abstract val pins: Set<String>
    protected abstract val ended: Boolean

    protected abstract fun labels(index: Int): List<String>

    protected abstract fun deliveries(thread: String): List<String>

    protected abstract fun choose(
        index: Int,
        option: Int,
    )

    protected abstract fun present(
        index: Int,
        pinId: String,
    )

    protected abstract fun submit(
        index: Int,
        target: T,
    )

    protected abstract fun dismiss(index: Int)

    public abstract fun send()

    public abstract fun fill(answers: List<String>)

    public abstract fun pinIt(id: String)

    public abstract fun act(target: T)

    public fun sendAll() {
        repeat(SEND_LIMIT) {
            if (!awaitingSend) return
            send()
        }
        fail("Still waiting for a send after $SEND_LIMIT inputs")
    }

    public fun choose(
        promptStart: String,
        labelStart: String,
    ) {
        val index = question(promptStart)
        val options = labels(index)
        choose(index, matchScenarioPrefix("option", labelStart, options.indices.associateWith { options[it] }))
    }

    public fun present(
        promptStart: String,
        pinId: String,
    ): Unit = present(question(promptStart), pinId)

    public fun submit(
        promptStart: String,
        target: T,
    ): Unit = submit(question(promptStart), target)

    public fun dismiss(promptStart: String): Unit = dismiss(question(promptStart))

    public fun fillCorrect(): Unit = fill(correctAnswers)

    public fun expectFlags(vararg names: String) {
        assertTrue(flags.containsAll(names.toList()), "Expected flags ${names.toList()}, found $flags")
    }

    public fun expectNoFlags(vararg names: String) {
        assertTrue(names.none { it in flags }, "Unexpected flags ${names.toSet().intersect(flags)}")
    }

    public fun expectPins(vararg ids: String) {
        assertTrue(pins.containsAll(ids.toList()), "Expected pins ${ids.toList()}, found $pins")
    }

    public fun expectDelivered(
        thread: String,
        textStart: String,
    ) {
        assertTrue(deliveries(thread).any { it.startsWith(textStart) }, "Missing '$textStart' in $thread")
    }

    public fun expectBlockedOn(promptStart: String) {
        assertEquals(question(promptStart), blocking, "Expected a blocking question starting with '$promptStart'")
    }

    public fun expectEnded() {
        assertTrue(ended, "Episode did not end cleanly")
    }

    private fun question(start: String): Int = matchScenarioPrefix("prompt", start, prompts)

    private companion object {
        const val SEND_LIMIT = 100_000
    }
}

internal fun matchScenarioPrefix(
    kind: String,
    start: String,
    lines: Map<Int, String>,
): Int {
    val matches = lines.filterValues { it.startsWith(start) }
    val candidates = matches.ifEmpty { lines }.values.joinToString(" / ")
    return matches.keys.singleOrNull() ?: fail("Expected one $kind starting with '$start'. Candidates: $candidates")
}

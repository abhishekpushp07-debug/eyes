package studio.script.compiler.check

import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

internal class FairWatchTest {
    private val laptop = watch("linked", "tove")

    @Test
    fun aTickThatTurnsBeforeTheQuestionIsASign() {
        assertEquals(null, unfair("09:01 ME: Are you there?", laptop))
        val late = "$laptop\nfrom = 'e1 message(tove, \"Where\")'"
        assertContains(unfair("09:01 ME: Are you there?", late).orEmpty(), "the player cannot know it.")
    }

    /** The screen holds a sign until the next thing comes in that chat, but not longer than the window stands open. */
    @Test
    fun aWindowThatShutsBeforeTheNextLineIsNoChance() {
        val chat = "09:01 ME: Are you there?\n* The lamp goes out\n09:01 Tove: Yes.\n* The lamp goes on"
        val title = title(chat)
        val season = title.with("watch" to "$laptop\nreader = 'rask'")
        assertEquals(emptyList(), season.problems, "nothing turns the window yet")
        val turns = mapOf("out" to StoryEvents.WATCH_CLOSED, "on" to StoryEvents.WATCH_OPENED)
        val ops =
            season.episodes.single().pack.ops.map { op ->
                turns[op.told.substringAfter("lamp goes ")]?.let { Op.Sys(SysEvent(it, mapOf("rule" to "lamp"))) } ?: op
            }
        val lowered = season.episodes.single()
        val pack = EpisodePack(lowered.pack.header, ops, lowered.pack.interactions)
        val input = SeasonInput(title.source, season.tree, listOf(lowered.copy(pack = pack)), season.books)
        assertContains(FairWatch.check(input).single().message, "the player cannot know it.")
    }

    @Test
    fun aTickCanTurnWhileTheQuestionWaits() {
        val ask = "? Ask?\n- [ok] Yes => {LENT}\n- [ok] No => Fine."
        val chat = "09:03 ME: Are you there?"
        val lent = "$laptop\ngiven = 'LENT'"
        assertEquals(null, unfair("$ask\n09:01 Tove: Hello.", lent, chat))
        assertContains(unfair("09:01 Tove: Hello.", lent, "$chat\n$ask").orEmpty(), "cannot know it.")
        assertEquals(null, unfair("09:01 Tove: Hello.", "$lent\npast = true", "$chat\n$ask"), "he scrolls up")
    }

    @Test
    fun aSilentWindowNeedsAHint() {
        val message = unfair("09:01 Tove: Hello.", laptop).orEmpty()
        assertContains(message, "'rask' reads 'tove' through 'lamp', and the player cannot know it.")
        val chat = "09:01 ME: Are you there?"
        assertContains(unfair(chat, watch("in-hand", "tove")).orEmpty(), "cannot know it.")
        assertContains(
            unfair("@ SMS · Tove\n$chat\n@ Tove", watch("linked", "sms-tove")).orEmpty(),
            "'sms-tove'",
            message = "a text has no ticks",
        )
        val told = "$laptop\ntold = 'e1 message(tove, \"His lamp\")'"
        assertEquals(null, unfair("09:01 Tove: His lamp is on again.", told))
        val late = "$laptop\ntold = 'e1 message(tove, \"He reads\")'"
        assertContains(
            unfair("09:01 Tove: Hello.", late).orEmpty(),
            "cannot know it.",
            message = "he has chosen already",
        )
    }

    @Test
    fun aHintInOneBranchIsNoneInTheOther() {
        val ask = "? Ask?\n- [ok] Yes => {ASKED}\n- [ok] No => Fine."
        val branch = "$ask\n% IF ASKED | One\n09:01 Tove: His lamp is on again.\n% END"
        val told = "${watch("in-hand", "tove")}\ntold = 'e1 message(tove, \"His lamp\")'"
        assertContains(unfair(branch, told).orEmpty(), "cannot know it in the world -ASKED.")
        assertEquals(null, unfair(branch, "$told\ngiven = 'ASKED'"), "in the other world nobody reads along")
    }

    /** His own second device shows itself on what comes in, not on what he writes. */
    @Test
    fun aBadgeThatSomebodyOpenedIsASign() {
        val own = watch("linked", "tove", through = "ona")
        val rows = "$own\nreader = 'runa'\nname = 'Tablet'"
        assertEquals(null, unfair("09:01 Tove: Hello.", rows))
        assertContains(unfair("09:01 ME: Hello?", rows, "09:02 ME: Hm?").orEmpty(), "'runa' reads 'tove'")
    }

    private fun watch(
        way: String,
        over: String,
        through: String = "tove",
    ) = "[[watch]]\nid = 'lamp'\nthrough = '$through'\nway = '$way'\nover = ['$over']"

    /** What the check says when these lines stand before the question. */
    private fun unfair(
        before: String,
        watch: String,
        last: String = "09:02 Tove: Where is the key?",
    ): String? {
        val rows = if ("reader" in watch) watch else "$watch\nreader = 'rask'"
        val season = title("$before\n$last").with("watch" to rows)
        assertEquals(emptyList(), season.problems.filter { it.code != WatchCodes.UNFAIR }.map { it.message })
        val problem = season.problems.singleOrNull()
        assertEquals(problem?.let { Severity.WARNING }, problem?.severity)
        return problem?.message
    }

    private fun title(before: String): SmallTitle {
        val key = "09:09 ME: The key is in the blue boot."
        val script =
            "@ Tove\n$before\n? Tell her.\n- [ok] Here => {HERE}\n- [ok] As a text => {TEXT}\n" +
                "% IF HERE | Here\n09:08 Tove: He reads this.\n$key\n% END\n% IF TEXT | There\n@ SMS · Tove\n$key\n% END"
        val ways =
            "[[choice]]\nat = 'Tell her.'\npresent = 'tool'\ntool = 'channel'\n" +
                "[[choice.option]]\nat = 'Here'\ntargets = ['thread(tove)']\n" +
                "[[choice.option]]\nat = 'As a text'\ntargets = ['thread(sms-tove)']\n"
        return SmallTitle(script).bind(EPISODE, ways)
    }

    private companion object {
        const val EPISODE = 1
    }
}

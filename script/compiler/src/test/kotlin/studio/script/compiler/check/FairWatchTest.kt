package studio.script.compiler.check

import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.SmallTitle
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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

    /** Two rows for one device: it was shut and came back. He saw it the first time, before he had to choose. */
    @Test
    fun aDeviceThatCameBackIsTheSameDevice() {
        val first = "$laptop\nreader = 'rask'\nuntil = 'e1 message(runa, \"Hi\")'\n"
        val again = laptop.replace("'lamp'", "'again'") + "\nreader = 'rask'\nfrom = 'e1 message(runa, \"Bye\")'\n"
        val runa = "@ Runa\n09:01 Runa: Hi.\n09:01 Runa: Bye.\n@ Tove"
        assertEquals(null, unfair("09:01 ME: Are you there?\n09:01 Tove: Yes.\n$runa", first + again))
        val late = unfair("09:01 ME: Are you there?\n$runa", first + again)
        assertContains(
            late.orEmpty(),
            "'again', and the player cannot know it.",
            message = "no window stood until she answered",
        )
        val other = first.replace("'tove'", "'runa'").replace("Hi", "Bye")
        val chat = "@ Runa\n09:01 ME: Hello?\n09:01 Runa: Yes.\n09:01 Runa: Bye.\n@ Tove"
        assertContains(unfair(chat, other + again).orEmpty(), "'again'")
    }

    @Test
    fun aMissedCallTakesTheLineAway() {
        val rows = "$laptop\npast = true\nfrom = 'e1 message(runa, \"Hi\")'"
        val later = "@ Runa\n09:03 Runa: Hi.\n@ Tove"
        assertEquals(null, unfair("09:01 ME: Are you there?\n$later", rows, ""), "without the call it stands")
        val call = "09:01 ME: Are you there?\n* Missed voice call · Tove · 09.02\n$later"
        assertContains(unfair(call, rows, "").orEmpty(), "cannot know it.")
    }

    @Test
    fun whoSitsThereNeedsNoWindow() {
        val group = "@ GROUP · Yard\n09:01 Rask: Who has a boat?\n@ Tove"
        assertEquals(null, unfair(group, watch("linked", "yard"), way = "yard" to "GROUP · Yard"))
    }

    /** The same season once more, as the second one. Only what stands before the question is known by then. */
    @Test
    fun whatAnEarlierSeasonToldIsKnown() {
        val folder = title("09:01 Tove: Hello.").source.titleDir
        val two = Files.createDirectories(folder.resolve("seasons/s2"))
        val files = listOf("e1.story", "e1.bind.toml")
        files.forEach { Files.copy(folder.resolve("seasons/s1/$it"), two.resolve(it)) }
        val page = folder.resolve("title.toml")
        val head = Files.readString(page)
        val one = "[[seasons]]" + head.substringAfter("[[seasons]]").substringBefore("[vocab]")
        Files.writeString(page, "$head\n" + one.replace("\"s1\"", "\"s2\"").replace("\"e1\"", "\"later\""))
        val book = Files.createDirectories(folder.resolve("book")).resolve("watch.toml")

        fun unfair(
            season: String,
            told: String,
        ): String? {
            Files.writeString(book, "$laptop\nreader = 'rask'\ntold = '$told\")'")
            val source = assertNotNull(ManifestReader.read(folder).getOrNull(), "manifest")
            return checkSeason(
                source,
                source.manifest.seasons.single { it.id.value == season },
            ).problems.singleOrNull()?.message
        }
        assertEquals(null, unfair("s2", "s1 e1 message(tove, \"He reads"))
        assertContains(unfair("s2", "s2 e1 message(tove, \"He reads").orEmpty(), "cannot know it.")
        assertContains(unfair("s1", "s2 e1 message(tove, \"Hello").orEmpty(), "cannot know it.")
    }

    /** Tonight it is a warning, and a release waits for it: the player pays for a reader he could not have noticed. */
    @Test
    fun aReleaseWaitsForAFairChance() {
        val small = title("09:01 Tove: Hello.\n09:02 Tove: Where is the key?")
        val tonight = small.with("watch" to "$laptop\nreader = 'rask'").problems.single { it.code == WatchCodes.UNFAIR }
        assertEquals(Severity.WARNING, tonight.severity)
        val release = Emitter.prepare(small.source, CompileOptions(release = true)).compilation.problems
        assertEquals(tonight.copy(severity = Severity.ERROR), release.single { it.code == WatchCodes.UNFAIR })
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
        way: Pair<String, String> = "sms-tove" to "SMS · Tove",
    ): String? {
        val rows = if ("reader" in watch) watch else "$watch\nreader = 'rask'"
        val season = title("$before\n$last", way).with("watch" to rows)
        assertEquals(emptyList(), season.problems.filter { it.code != WatchCodes.UNFAIR }.map { it.message })
        val problem = season.problems.singleOrNull()
        assertEquals(problem?.let { Severity.WARNING }, problem?.severity)
        return problem?.message
    }

    private fun title(
        before: String,
        way: Pair<String, String> = "sms-tove" to "SMS · Tove",
    ): SmallTitle {
        val key = "09:09 ME: The key is in the blue boot."
        val script =
            "@ Tove\n$before\n? Tell her.\n- [ok] Here => {HERE}\n- [ok] As a text => {TEXT}\n" +
                "% IF HERE | Here\n09:08 Tove: He reads this.\n$key\n% END\n" +
                "% IF TEXT | There\n@ ${way.second}\n$key\n% END\n" +
                "* 09:10 · The lamp goes out."
        val ways =
            "[[choice]]\nat = 'Tell her.'\npresent = 'tool'\ntool = 'channel'\n" +
                "[[choice.option]]\nat = 'Here'\ntargets = ['thread(tove)']\n" +
                "[[choice.option]]\nat = 'As a text'\ntargets = ['thread(${way.first})']\n"
        return SmallTitle(script).bind(EPISODE, ways)
    }

    private companion object {
        const val EPISODE = 1
    }
}

package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.SmallTitle
import studio.script.compiler.check.WatchCodes
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines of made-up files.
internal class WatchReaderTest {
    private val title =
        SmallTitle(
            """
            @ Tove
            09:00 Tove: Where did you leave it?
            ? What do you do?
            - [ok] Log the laptop out => It is gone from the list. {CUT}
            - [ok] Leave it => Nothing happens.
            """,
            """
            * You are at the hall · a laptop hums on the desk
            @ SMS · Tove
            10:00 Tove: Under the third pot.
            """,
        )

    private fun ids(vararg names: String) = names.map(::ThreadId).toSet()

    @Test
    fun aGoodFileGivesOneRowForEachTable() {
        val rows =
            assertNotNull(title.read(GOOD).getOrNull())
        val (laptop, everything, hand, tablet, work) = rows
        val (rask, tove, ona) = listOf("rask", "tove", "ona").map(::ContactId)
        val open = FlagExpr.parse("-CUT").getOrNull()
        assertEquals(
            WatchRule("laptop", rask, tove, ids("tove", "yard", "old"), WatchWay.LINKED, given = open, past = true),
            laptop.rule,
            "every conversation of the app that she is in, and none that she is not",
        )
        assertEquals(listOf(1 to 3, 2 to 2), listOf(laptop.from, laptop.until).map { it?.episode to it?.line?.line })
        assertEquals(ids("tove", "rask", "sms-tove", "yard", "old"), everything.rule.threads, "never her own chat")
        assertEquals(mapOf("name" to "Night Light", "place" to "may read notifications"), everything.label)
        assertEquals(WatchWay.IN_HAND to ids("tove", "sms-tove"), hand.rule.way to hand.rule.threads)
        assertEquals(SeasonPoint(2), hand.told)
        assertEquals(WatchRule("tablet", ona, ona, emptySet(), WatchWay.LINKED), tablet.rule)
        assertEquals(SeasonPoint(1) to SeasonPoint(2), tablet.from to work.from)
        assertEquals(listOf(1, 12, 22, 31, 36), rows.map { it.ref.line }, "a row stands at its heading")
    }

    private val good =
        listOf("[[watch]]", "id = 'laptop'", "reader = 'rask'", "through = 'tove'") +
            listOf("way = 'linked'", "over = 'tove'", "from = 'e1'")

    /** The good row with other words from [line] on. */
    private fun bad(
        line: Int,
        text: String,
        code: ProblemCode = WatchCodes.ROW,
    ) = Triple(line, (good.take(line - 1) + text + good.drop(line)).joinToString("\n"), code)

    @Test
    fun everyBadFileHasItsOneProblemAtItsLine() {
        val cases =
            listOf(
                bad(3, "reader = \"nils\""),
                bad(3, "reader = \"tove\""),
                bad(4, "through = \"nobody\""),
                bad(6, "over = \"cellar\""),
                bad(6, "over = [\"tove\", \"app:mail\"]"),
                bad(6, "over = \"runa\""),
                bad(7, "from = \"e7\""),
                bad(7, "from = \"tomorrow\""),
                bad(8, "until = \"e1\""),
                bad(8, "given = \"-LOUD\""),
                bad(7, "from = 'e1 · message(tove, \"Who\")'", ProblemCode.BIND_ANCHOR_NOT_FOUND),
                bad(8, "colour = \"red\"", ProblemCode.PARSE_KEY_UNKNOWN),
                bad(5, "way = \"wire\"", ProblemCode.PARSE_VALUE_INVALID),
                bad(2, "id = \"My Laptop\"", ProblemCode.PARSE_VALUE_INVALID),
                bad(8, "past = \"yes\"", ProblemCode.PARSE_VALUE_INVALID),
                bad(8, good.joinToString("\n"), ProblemCode.BIND_DUPLICATE_KEY),
                Triple(
                    1,
                    good.drop(2).let { listOf(good.first()) + it }.joinToString("\n"),
                    ProblemCode.PARSE_KEY_MISSING,
                ),
                Triple(1, "[[window]]\nid = \"a\"", ProblemCode.PARSE_KEY_UNKNOWN),
                Triple(1, "watch = 4", ProblemCode.PARSE_VALUE_INVALID),
            )
        for ((line, text, code) in cases) {
            val found = title.read(text).problemsOrEmpty().map { Triple(it.code, it.ref?.line, it.ref?.file) }
            assertEquals(listOf(Triple(code, line, WatchReader.FILE)), found, text.lines()[line - 1])
        }
        assertEquals(emptyList(), title.read(good.joinToString("\n")).problemsOrEmpty())
    }

    @Test
    fun aWindowOnThePlayersOwnAccountNeedsANameForThePage() {
        val text =
            """
            [[watch]]
            id = "laptop"
            reader = "rask"
            through = "ona"
            way = "linked"
            over = "tove"
            from = "e1"
            """
        val problem = title.read(text).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_KEY_MISSING to 1, problem.code to problem.ref?.line)
    }

    private companion object {
        const val GOOD =
            """
            [[watch]]
            id = "laptop"
            reader = "rask"
            through = "tove"
            way = "linked"
            over = "app:chat"
            from = 'e1 · message(tove, "Where did")'
            until = "e2 · event(\"You are at\")"
            given = "-CUT"
            past = true

            [[watch]]
            id = "everything"
            reader = "runa"
            through = "ona"
            way = "granted"
            name = "Night Light"
            place = "may read notifications"
            over = "all"
            from = "e1"

            [[watch]]
            id = "hand"
            reader = "rask"
            through = "tove"
            way = "in-hand"
            over = ["sms-tove", "tove"]
            from = "e1 · What do you do?"
            told = "e2"

            [[device]]
            id = "tablet"
            name = "Old tablet"
            place = "Kitchen"

            [[device]]
            id = "work"
            name = "Desk"
            from = "e2"
            given = "-CUT"
            """
    }
}

package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.SmallTitle
import studio.script.compiler.bookFaults
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.DeviceName
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines of made-up files.
internal class WatchRowsTest {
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
    fun aGoodFileGivesOneRuleForEachRow() {
        val checked = title.with("watch" to GOOD)
        assertEquals(emptyList(), checked.bookFaults())
        val (first, second) = checked.episodes.map { assertNotNull(WatchTable.TABLE.of(it.pack)).rules }
        assertEquals(listOf("laptop", "everything", "hand", "tablet"), first.map { it.id })
        assertEquals(listOf("laptop", "everything", "hand", "tablet", "work"), second.map { it.id })
        val (laptop, everything, hand, tablet) = second
        val (rask, tove, ona) = listOf("rask", "tove", "ona").map(::ContactId)
        assertEquals(
            Triple(rask, tove, ids("tove", "yard", "old")),
            Triple(laptop.reader, laptop.through, laptop.threads),
            "every conversation of the app that she is in, and none that she is not",
        )
        assertEquals(Triple(WatchWay.LINKED, "-CUT", true), Triple(laptop.way, laptop.given.toString(), laptop.past))
        assertEquals(BEFORE_EPISODE to true, laptop.from to (laptop.until != null))
        assertEquals(ids("tove", "rask", "sms-tove", "yard", "old"), everything.threads, "never her own chat")
        assertEquals(WatchWay.IN_HAND to ids("tove", "sms-tove"), hand.way to hand.threads)
        assertEquals(WatchRule("tablet", ona, ona, emptySet(), WatchWay.LINKED), tablet)
        assertEquals(
            tove to ona,
            second.last().run { reader to through },
            "she holds it, and it is on the player's account",
        )
        val names = assertNotNull(DeviceNames.TABLE.of(checked.episodes.first().pack)).device
        assertEquals(DeviceName("Night Light", "may read notifications"), names["everything"])
        assertEquals(setOf("everything", "tablet"), names.keys, "a name never comes before its window")
    }

    private val good =
        listOf("[[watch]]", "id = 'laptop'", "reader = 'rask'", "through = 'tove'") +
            listOf("way = 'linked'", "over = ['tove']", "past = true")

    /** The good row with other words from [line] on. */
    private fun bad(
        line: Int,
        text: String,
        code: ProblemCode = WatchCodes.ROW,
    ) = Triple(line, (good.take(line - 1) + text + good.drop(line)).joinToString("\n"), code)

    @Test
    fun everyBadFileHasItsOneProblemAtItsLine() {
        val shape = ProblemCode.BIND_INVALID
        val cases =
            listOf(
                bad(3, "reader = \"nils\"", shape),
                bad(3, "reader = \"tove\""),
                bad(4, "through = \"nobody\"", shape),
                bad(4, "through = \"ona\"").copy(first = 1),
                bad(6, "over = [\"cellar\"]"),
                bad(6, "over = [\"tove\", \"app:mail\"]"),
                bad(6, "over = [\"runa\"]"),
                bad(8, "until = 'e1'", shape),
                bad(8, "from = 'e7 event(\"You are at\")'", shape),
                bad(8, "until = 'e1 What do you do?'\nfrom = 'e2 event(\"You are at\")'").copy(first = 1),
                bad(8, "given = \"-LOUD\"", shape),
                bad(8, "from = 'e1 message(tove, \"Who\")'", ProblemCode.BIND_ANCHOR_NOT_FOUND),
                bad(8, "colour = \"red\"", shape),
                bad(5, "way = \"wire\"", shape),
                bad(2, "id = \"My Laptop\"").copy(first = 1),
                bad(8, good.joinToString("\n"), ProblemCode.BIND_DUPLICATE_KEY),
                bad(8, "[[device]]\nid = 'laptop'\nname = 'Lamp'"),
                bad(8, "[[device]]\nid = 'tablet'\nname = 'Lamp'\nby = 'ona'").copy(first = 11),
                bad(8, "[[device]]\nid = 'tablet'\nname = 'Lamp'\nby = 'nils'", shape).copy(first = 11),
                Triple(1, "[[window]]\nid = \"a\"", shape),
            )
        for ((line, text, code) in cases) {
            val found = title.with("watch" to text).bookFaults().map { Triple(it.code, it.ref?.line, it.ref?.file) }
            assertEquals(listOf(Triple(code, line, "book/watch.toml")), found, text)
        }
        assertEquals(emptyList(), title.with("watch" to good.joinToString("\n")).bookFaults())
    }

    /** Nobody looks for a phone in somebody's hand on the page of devices, so it needs no name. */
    @Test
    fun aPhoneInSomebodysHandNeedsNoName() {
        val hand = "[[watch]]\nid = 'hand'\nreader = 'rask'\nthrough = 'ona'\nway = 'in-hand'\nover = ['tove']"
        assertEquals(emptyList(), title.with("watch" to hand).bookFaults())
    }

    private companion object {
        const val GOOD =
            """
            [[watch]]
            id = "laptop"
            reader = "rask"
            through = "tove"
            way = "linked"
            over = ["app:chat"]
            from = 'e1 message(tove, "Where did")'
            until = 'e2 event("You are at")'
            given = "-CUT"
            past = true

            [[watch]]
            id = "everything"
            reader = "runa"
            through = "ona"
            way = "granted"
            name = "Night Light"
            place = "may read notifications"
            over = ["all"]

            [[watch]]
            id = "hand"
            reader = "rask"
            through = "tove"
            way = "in-hand"
            over = ["sms-tove", "tove"]
            from = "e1 What do you do?"
            told = 'e2 event("You are at")'

            [[device]]
            id = "tablet"
            name = "Old tablet"
            place = "Kitchen"

            [[device]]
            id = "work"
            name = "Desk"
            by = "tove"
            from = 'e2 event("You are at")'
            given = "-CUT"
            """
    }
}

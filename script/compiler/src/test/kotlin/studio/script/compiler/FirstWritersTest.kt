package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whoever passes a sentence on is no witness of it. `chain(..)` never makes a pair that the bench would send back. */
internal class FirstWritersTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val table = PairTable(temp)

    private fun twoVoices(
        chats: String,
        one: String,
        other: String,
        binding: String = "",
    ): Boolean = table.twoVoices(chats, one, other, binding)

    @Test
    fun twoPeopleWhoWriteOkayByThemselvesAreTwoVoices() {
        val chats =
            """
            @ Nell
            10:01 Nell: Okay.
            @ Kit
            10:02 Kit: Okay.
            10:02 Kit: I saw a light.
            10:03 ME: [forwarded] Okay.
            @ Number withheld
            10:03 ME: [forwarded] Okay.
            """
        val nells = "message(nell, \"Okay\")"
        val kits = "message(kit, \"Okay\")"
        val passed = "message(hidden, \"[forwarded] Okay\")"
        assertTrue(twoVoices(chats, nells, kits))
        assertFalse(twoVoices(chats, nells, passed), "Nell was the first")
        assertTrue(twoVoices(chats, kits, passed), "Kit wrote it later, and by himself")
        val beside = "message(kit, \"[forwarded] Okay\")"
        for (own in listOf(nells, "message(kit, \"I saw\")")) {
            assertFalse(twoVoices(chats, beside, own), "in this chat the room finds Kit's own Okay first")
        }
    }

    @Test
    fun aSentenceThatTwoPeoplePassOnCarriesNothing() {
        val chats =
            """
            @ Nell
            10:01 Nell: [forwarded] The shutter was open.
            10:02 Nell: I closed at noon.
            @ Kit
            10:03 Kit: [forwarded] the shutter  was open
            """
        assertFalse(
            twoVoices(chats, "message(nell, \"[forwarded] The shutter\")", "message(kit, \"[forwarded] the shutter\")"),
        )
        assertTrue(twoVoices(chats, "message(nell, \"[forwarded] The shutter\")", "message(nell, \"I closed\")"))
        assertTrue(twoVoices(chats, "message(kit, \"[forwarded] the shutter\")", "message(nell, \"I closed\")"))
    }

    /** An answer the player need not give, and a branch he need not see: whoever wrote it there may be the first. */
    @Test
    fun whoeverMayBeTheFirstWriterMakesNoPair() {
        val chats =
            """
            @ Nell
            10:01 Nell: I closed at noon.
            ? Reply
            - [ok] When? => Nell: "The shutter was open." · Nell: "Go home." {ASKED}
            - [ok] The bell rang => Nell: "It did."
            % IF ASKED | Kit writes himself
            @ Kit
            10:03 Kit: A blue label.
            % END
            @ Kit
            10:04 Kit: I saw a light.
            10:05 ME: I heard nothing.
            10:06 Kit: [forwarded] The shutter was open.
            10:07 Kit: [forwarded] A blue label.
            10:08 Kit: [forwarded] The bell rang
            """
        val nell = "message(nell, \"I closed\")"
        val kit = "message(kit, \"I saw\")"
        val me = "message(kit, \"I heard\")"
        val shutter = "message(kit, \"[forwarded] The shutter\")"
        val label = "message(kit, 10:07, \"[forwarded] A blue\")"
        val bell = "message(kit, \"[forwarded] The bell\")"
        for ((passed, writer) in mapOf(shutter to nell, label to kit, bell to me)) {
            assertEquals(listOf(writer), listOf(nell, kit, me).filterNot { twoVoices(chats, passed, it) }, passed)
        }
        assertTrue(twoVoices(chats, shutter, label))
    }

    @Test
    fun aNumberThatPassesOnOrWroteFirstStaysANumber() {
        val chats =
            """
            @ Number withheld
            10:01 Kit: The shutter was open.
            10:02 Kit: Ask her.
            @ Nell
            10:03 Nell: [forwarded] The shutter was open.
            """
        val passed = "message(nell, \"[forwarded] The shutter\")"
        assertFalse(twoVoices(chats, passed, "message(hidden, \"Ask her\")"))
        val told = table.room(chats + "@ Kit\n10:04 Kit: I saw a light.", listOf(passed, "message(kit, \"I saw\")"))
        assertEquals(
            emptyList(),
            told.problems.filter { PairTable.ONE_VOICE in it.message },
            "the bench cannot know it",
        )
    }

    @Test
    fun aPictureIsKnownByThePictureAndNotByWhatStandsUnderIt() {
        val chats =
            """
            @ Nell
            10:01 Nell: [photo] The gate
            10:02 Nell: I closed at noon.
            @ Kit
            10:03 Kit: [forwarded] [photo] Look at this
            10:04 Kit: [forwarded] [photo] The gate
            10:05 Kit: I saw a light.
            """

        fun art(
            at: String,
            asset: String,
        ) = "[[art]]\nat = 'message($at)'\nassets = [\"$asset\"]\n"
        val binding =
            art("nell, \"[photo]\"", "gate") + art("kit, 10:03, \"[forwarded]\"", "gate") +
                art("kit, 10:04, \"[forwarded]\"", "door")
        val nell = "message(nell, \"I closed\")"
        val same = "message(kit, 10:03, \"[forwarded] [photo] Look\")"
        val other = "message(kit, 10:04, \"[forwarded] [photo] The gate\")"
        assertFalse(twoVoices(chats, same, nell, binding))
        assertTrue(twoVoices(chats, other, nell, binding))
        assertFalse(twoVoices(chats, other, nell), "without the pictures only the words are left")
        assertTrue(twoVoices(chats, same, "message(kit, \"I saw\")", binding))
    }

    /** A line with a date may stand in the script after a younger one. */
    @Test
    fun theOldestIsTheOneThatWasWrittenFirst() {
        val chats =
            """
            @ Kit
            10:02 Kit: The shutter was open.
            10:03 Kit: I saw a light.
            @ Nell
            27 Feb 2028 Nell: The shutter was open.
            10:04 Nell: I closed at noon.
            @ Number withheld
            10:05 ME: [forwarded] The shutter was open.
            """
        val passed = "message(hidden, \"[forwarded] The shutter\")"
        assertFalse(twoVoices(chats, passed, "message(nell, \"I closed\")"))
        assertTrue(twoVoices(chats, passed, "message(kit, \"I saw\")"))
    }

    /** Until then the one who wrote it next is the first he has read. */
    @Test
    fun aWriterWhomThePlayerMayNotHaveReadDoesNotHideTheNextOne() {
        val branch = "% IF ASKED | Nell writes first\n@ Nell\n10:02 Nell: The shutter was open.\n% END"
        val past = "@ Old chat\n27 Feb 2028 Nell: The shutter was open."
        for (unread in listOf(branch, past)) {
            val chats =
                """
                @ Nell
                10:00 Nell: I closed at noon.
                ? Reply
                - [ok] When? => Nell: "At noon." {ASKED}
                - [ok] Good => Nell: "It is."
                UNREAD
                @ Kit
                10:03 Kit: The shutter was open.
                10:04 Kit: I saw a light.
                @ Number withheld
                10:05 ME: [forwarded] The shutter was open.
                10:06 ME: I heard nothing.
                """.trimIndent().replace("UNREAD", unread)
            val passed = "message(hidden, \"[forwarded] The shutter\")"
            assertFalse(twoVoices(chats, passed, "message(kit, \"I saw\")"), unread)
            assertFalse(twoVoices(chats, passed, "message(nell, \"I closed\")"), unread)
            assertTrue(twoVoices(chats, passed, "message(hidden, \"I heard\")"), unread)
        }
    }
}

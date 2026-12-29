package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.ProofVoices
import studio.script.compiler.bind.TargetScope
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A forwarded message as a proof: laid down itself, cut into a pin, or carried over from another evening. */
internal class ForwardedProofsTest {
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
    fun aPinCutFromAForwardSpeaksWithItsFirstWriter() {
        val chats =
            """
            @ Nell
            10:01 Nell: I closed at noon.
            @ Kit
            10:02 Kit: [forwarded] The shutter was open.
            10:03 Kit: I saw a light.
            + P01 | Forward | A sentence about a shutter.
            """
        val pin = "[[pin]]\nid = \"P01\"\nsource = 'message(kit, 10:02, \"The shutter\")'"
        val cut = "pin(P01)"
        assertTrue(twoVoices(chats, cut, "message(kit, \"I saw\")", pin))
        assertTrue(twoVoices(chats, cut, "message(nell, \"I closed\")", pin))
        assertFalse(twoVoices(chats, cut, "message(kit, \"[forwarded] The shutter\")", pin))
        val first = chats.replace("I closed at noon.", "The shutter was open.")
        assertFalse(twoVoices(first, cut, "message(nell, \"The shutter\")", pin))
        val named = PairTable.hearing("P01 = \"kit\"")
        val kit = "message(kit, \"I saw\")"
        assertFalse(twoVoices("$chats* All rise", cut, kit, "$pin\n$named"), "the writer says that it is Kit's word")
    }

    /** On a road without Nell's answer the bench hears two copies of one sentence, whatever the writer says of the pin. */
    @Test
    fun theWritersWordForAPinDoesNotHideWhereItWasCut() {
        val chats =
            """
            @ Nell
            ? Reply
            - [ok] When? => Nell: "The shutter was open."
            - [ok] Good => Nell: "It is."
            10:01 Nell: [forwarded] The shutter was open.
            @ Kit
            10:02 Kit: [forwarded] The shutter was open.
            + P01 | Forward | A sentence about a shutter.
            * All rise
            """
        val pin = "[[pin]]\nid = \"P01\"\nsource = 'message(kit, 10:02, \"The shutter\")'\n"
        val copy = "message(nell, \"[forwarded] The shutter\")"
        assertFalse(twoVoices(chats, "pin(P01)", copy, pin + PairTable.hearing("P01 = \"kit\"")))
    }

    /** Only the finished season knows the old chat, so there the writer is told, and `voices` is his way out. */
    @Test
    fun aPinOfAnEarlierEpisodeThatTheBenchWouldTakeForTheSameVoiceIsToldToTheWriter() {
        val before = BEFORE to "[[pin]]\nid = \"P01\"\nsource = 'message(kit, 10:02, \"The shutter\")'"
        val chats = "@ Nell\n10:01 Nell: I closed at noon.\n@ Kit\n10:03 Kit: I saw a light.\n* All rise"
        val kit = "message(kit, \"I saw\")"
        for ((other, voices, told) in listOf(
            Triple(kit, "", "and both may be kit. $WAY"),
            Triple("message(nell, \"I closed\")", "", null),
            Triple(kit, "P01 = \"nell\"", null),
        )) {
            val room = table.room(chats, listOf("pin(P01)", other), PairTable.hearing(voices), before)
            val sentences = room.problems.filter { it.code == ProblemCode.STORY_PROOF_SAME_SOURCE }
            assertEquals(ONE, table.pairs(room))
            assertEquals(
                listOfNotNull(told),
                sentences.map { it.message.takeLast(told.orEmpty().length) },
                "$other $voices",
            )
        }
    }

    /** The finished pack has only the target. Its words are the business of whoever compares them. */
    @Test
    fun theFinishedTargetHasTheVoiceOfTheLineItWasReadFrom() {
        val chats =
            """
            @ Nell
            10:01 Nell: [forwarded] The shutter was open.
            @ Kit
            10:03 Kit: [forwarded: Two notes about a key]
            10:04 Kit: I saw a light.
            """
        val light = "message(kit, \"I saw\")"
        val room = table.room(chats, listOf("message(nell, \"[forwarded]\")", light))
        val scope = TargetScope(room.anchors, room.file, emptySet())
        val voices = ProofVoices(scope)
        for ((written, voice) in mapOf(
            "message(nell, \"[forwarded] The\")" to "words:the shutter was open",
            "message(kit, \"[forwarded: Two\")" to "words:two notes about a key",
            light to "kit",
        )) {
            assertEquals(voice, voices.of(written)?.heard)
            assertEquals(voice, scope.target(written, SourceRef("e1.bind.toml", ONE))?.let(voices::of)?.heard)
        }
    }

    /** Tonight nobody has seen who wrote it, but it stands in the story. */
    @Test
    fun aWriterOfAnEarlierEpisodeIsStillTheFirst() {
        val before = BEFORE.replace("Kit: [forwarded]", "Kit:")
        val chats = "@ Nell\n10:01 Nell: [forwarded] The shutter was open.\n@ Kit\n10:03 Kit: I saw a light."
        val proofs = listOf("message(nell, \"[forwarded] The shutter\")", "message(kit, \"I saw\")")
        val problem =
            table.room(chats, proofs, earlier = before to "").problems.first {
                PairTable.ONE_VOICE in
                    it.message
            }
        assertEquals("e2.bind.toml", problem.ref?.file)
    }

    /** Of two bubbles with the same words the source of a pin means the one of its minute. */
    @Test
    fun aPinIsCutFromTheMessageOfItsMinute() {
        val chats =
            """
            @ Nell
            10:01 Nell: Okay.
            10:01 Nell: I closed at noon.
            @ Kit
            10:02 Kit: Okay.
            10:02 Kit: I saw a light.
            10:03 ME: [forwarded] Okay.
            + P01 | Forward | One word.
            """
        val pin = "[[pin]]\nid = \"P01\"\nsource = 'message(kit, 10:03, \"Okay\")'"
        assertTrue(twoVoices(chats, "pin(P01)", "message(kit, \"I saw\")", pin))
        assertFalse(twoVoices(chats, "pin(P01)", "message(nell, \"I closed\")", pin))
    }

    private companion object {
        const val ONE = 1
        const val WAY =
            "The bench will not take them together: say under voices whose word each paper is, or leave one of them out"
        val BEFORE =
            """
            = EP 1 | Before | 28 Feb 2028 | A sentence goes from hand to hand.
            @ Kit
            10:02 Kit: [forwarded] The shutter was open.
            + P01 | Forward | A sentence about a shutter.
            ! 10:09 · Chats · One new message.
            """.trimIndent()
    }
}

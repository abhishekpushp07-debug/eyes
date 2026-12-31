package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.ChainTargets
import studio.script.compiler.bind.ProofVoices
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.Voice
import studio.script.compiler.bind.apart
import studio.script.compiler.bind.written
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class ChainTargetsTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** The question of one room and the declared voices, as the sitting around it gives them. */
    private class Table(
        room: Room,
        declared: Map<String, String> = emptyMap(),
        prompt: String = "What carries it?",
    ) {
        private val block = room.file.blocks("choice").single { it["at"] == prompt }
        private val answers = TargetScope(room.anchors, room.file, emptySet())
        val ref = block.ref
        private val voices = ProofVoices(answers, declared)

        fun item(raw: String): Target? = answers.target(raw, ref)

        fun voice(raw: String): Voice = voices.of(assertNotNull(item(raw), raw))

        fun chain(vararg args: String): Outcome<List<Target>> = ChainTargets(voices, ::item).read(args.asList(), block)

        /** Every accepted group, as the writer would write it. */
        fun sets(vararg args: String): List<String> {
            val targets = assertNotNull(chain(*args).getOrNull(), "${chain(*args).problemsOrEmpty()}")
            return targets.map { target ->
                val group = (target as Target.Against).target as SetOf
                assertEquals(group.items.size, group.enough)
                group.written()
            }
        }

        fun refusal(vararg args: String): String {
            val problem = chain(*args).problemsOrEmpty().single()
            assertEquals(ref, problem.ref)
            return problem.message
        }
    }

    private fun table(declared: Map<String, String> = emptyMap()) =
        Table(Room.of(temp.newFolder().toPath(), STORY, BINDING), declared)

    @Test
    fun threeProofsOfTwoVoicesMakeTwoPairs() {
        val table = table(mapOf("P01" to "nell"))
        assertEquals(
            listOf("pin(P01) and pin(P02)", "message(nell, \"I closed at nine.\") and pin(P02)"),
            table.sets("shut", "2", "pin(P01)", "message(nell, \"I closed\")", "pin(P02)"),
        )
    }

    @Test
    fun theHearingTakesOnePaperOfHersAndTheDriver() {
        val room = Room(Fixtures.repoRoot().resolve("titles/_fixtures/p70"))
        val voices =
            room.sittings.values
                .single()
                .voices
        val driver = "message(bea, \"I was at her side hatch \")"
        val mine = arrayOf("pin(P01)", "pin(P02)", "line(register, 4)")
        val sets =
            Table(room, voices, "What do you show Miss Odell now?")
                .sets("stamp", "2", *mine, "pin(P05)", "message(bea, \"I was at her side hatch\")")
        assertEquals(mine.flatMap { listOf("$it and pin(P05)", "$it and $driver") }, sets)
    }

    @Test
    fun eightProofsMakeFiftySixTriplesAndNineAreTooMany() {
        val pins = (FIRST..LAST).map { "pin(P0$it)" }.toTypedArray()
        val table = table()
        assertEquals(EIGHT_CHOOSE_THREE, table.sets("shut", "3", *pins.copyOf(pins.size - FIRST).requireNoNulls()).size)
        assertContains(table.refusal("shut", "3", *pins), "more than 60 ways")
    }

    @Test
    fun theSameProofsInTwoOptionsAreShared() {
        val table = table()

        fun targets(vararg args: String) = assertNotNull(table.chain("shut", "2", *args).getOrNull())
        val one = targets("pin(P01)", "pin(P02)")
        val other = targets("pin(P03)", "pin(P02)", "pin(P01)")
        val problem = mapOf(FIRST to one, LAST to other).apart(table.ref).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_TARGET_SHARED, problem.code)
        assertContains(problem.message, "pin(P02) and pin(P01)")
        val apart = mapOf(FIRST to one + one, LAST to targets("pin(P03)", "pin(P02)"))
        assertEquals(apart, apart.apart(table.ref).getOrNull())
    }

    /** The bench cannot know who calls. The check that follows can, and tells the writer. */
    @Test
    fun aNumberIsAVoiceOfItsOwnUntilTheStoryNamesIt() {
        val declared = mapOf("caller" to "P07", "P07" to "nell", "P04" to "caller", "P05" to "P07", "P06" to "nell")
        val table = table(declared)
        val number = Voice("number:caller", "nell")
        assertEquals(number, table.voice("message(caller-line, \"Ask her\")"))
        assertEquals(number, table.voice("pin(P06)"), "a pin must not name the number it was cut from")
        assertEquals(number, table.voice("pin(P04)"))
        assertEquals(Voice("P05", "nell"), table.voice("pin(P05)"))
        assertEquals(Voice("number:hidden", "kit"), table.voice("message(hidden, \"She did\")"))
        assertEquals(Voice("ash"), table.voice("message(hidden, \"Who is\")"))
        assertEquals(Voice("P08"), table.voice("pin(P08)"))
    }

    /** An old chat shows a line as it was typed. The voice is who sent it, also when there was a picture above the words. */
    @Test
    fun whoSentAnOldPictureIsItsVoice() {
        val old = "@ Old chat\n1 Mar 2027 Kit: [photo] Look at the shutter.\n@ Nell\n"
        val room = Room.of(temp.newFolder().toPath(), STORY.replace("@ Nell\n", old), BINDING)
        assertEquals(Voice("kit"), Table(room).voice("message(old, \"[photo] Look\")"))
    }

    @Test
    fun aMistakeIsAnsweredWithTheWayOut() {
        val table = table(mapOf("P01" to "nell", "P03" to "nell"))
        val cases =
            mapOf(
                arrayOf("open", "2", "pin(P01)", "pin(P02)") to "Declare open with [[choice.claim]]",
                arrayOf("shut", "pin(P01)", "pin(P02)") to "say how many voices it takes, 2 or more",
                arrayOf("shut", "1", "pin(P01)", "pin(P02)") to "One paper alone is against(shut, ..)",
                arrayOf("shut", "2", "pin(P01)", "pin(P77)", "line(no, 1)") to "unknown proof pin(P77), line(no, 1)",
                arrayOf("shut", "2", "pin(P01)", "against(shut, pin(P02))") to "unknown proof against(shut, pin(P02))",
                arrayOf("shut", "2", "pin(P01)", "pin(P03)") to "no 2 of these have different voices",
                arrayOf("shut") to "say how many voices it takes",
                emptyArray<String>() to "chain(, ..): nothing to carry",
            )
        for ((args, sentence) in cases) assertContains(table.refusal(*args), sentence)
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 9
        const val EIGHT_CHOOSE_THREE = 56
        val STORY =
            """
            = EP 1 | Room | 2 Mar 2028 | A little room where two voices have to carry one claim.
            @ Nell
            10:00 Nell: I closed at nine.
            @ +44 001
            10:02 +44 001: Ask her about the key.
            @ Number withheld
            10:03 Kit: She did not close.
            10:04 ME: Who is this?
            """.trimIndent() +
                (FIRST..LAST).joinToString("\n", "\n", "\n") { "+ P0$it | Paper $it | A sheet with the number $it." } +
                """
                ? What carries it?
                - [ok] These => Kit: "Good."
                ! 10:05 · Nell · Well?
                """.trimIndent()
        val BINDING =
            """
            [[pin]]
            id = "P06"
            source = 'message(caller-line, "Ask her")'
            [[choice]]
            at = "What carries it?"
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "I closed")'
            """.trimIndent()
    }
}

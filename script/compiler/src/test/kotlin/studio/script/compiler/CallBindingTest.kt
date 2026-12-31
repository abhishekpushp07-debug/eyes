package studio.script.compiler

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CallBindingTest {
    @get:Rule val folder = TemporaryFolder()

    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    private fun compile(
        binding: String,
        apps: String = CallFixture.CALLS_APP,
    ): CompiledCalls = fixture.compile(SCRIPT, binding, apps)

    private fun refused(
        binding: String,
        apps: String = CallFixture.CALLS_APP,
    ): List<ProblemCode> = compile(binding, apps).errors.map { it.code }

    @Test
    fun aRingSetsTheDeadlineAndRunsOutToItsOption() {
        val bound = compile(choice(ANSWER, RING_OUT, DECLINE, MESSAGE))
        assertEquals(emptyList(), bound.errors)
        val pc = bound.pack.ops.indexOfFirst { it is Op.Ask }
        val fields = bound.pack.direction.getValue("choice.$pc")
        assertEquals(roles, fields.getValue("call").jsonArray.map { it.jsonPrimitive.content })
        assertEquals(JsonPrimitive(EIGHTEEN_SECONDS), fields["deadline"])
        assertEquals(JsonPrimitive(roles.indexOf("ringout")), fields["onTimeout"])
        assertEquals(JsonPrimitive(SIX), fields["ring"])
    }

    @Test
    fun theBoundPackIsTheSameStoryAsThePlainOne() {
        val plain = compile("[[choice]]\nat = \"Ravi\"\n[[choice.option]]\nat = \"Baad\"\nsay = true\n")
        val bound = compile(choice(ANSWER, DECLINE, MESSAGE, RING_OUT) + HAND)
        assertEquals(emptyList(), bound.errors)
        assertEquals(plain.pack.header.structureHash, bound.pack.header.structureHash)
        assertNotEquals(plain.pack.direction, bound.pack.direction)
        assertEquals(plain.pack.ops, bound.pack.ops)
    }

    /** The other half of the studio writes the same ring in its own words. The pack cannot tell who wrote it. */
    @Test
    fun theSecondSpellingGivesTheSameBytes() {
        val ours = choice(ANSWER, DECLINE, MESSAGE, RING_OUT)
        val theirs = ours.replace("call = ", "role = ").replace(RINGS, "present = \"call\"\nfrom = \"Ravi\"\n$RINGS")
        val bound = compile(theirs)
        assertEquals(emptyList(), bound.errors)
        assertEquals(compile(ours).pack, bound.pack)
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(theirs.replace("\"Ravi\"\nring", "\"Kavya\"\nring")))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused("[[choice]]\nat = \"Ravi\"\npresent = \"call\"\n"))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused("[[choice]]\nat = \"Ravi\"\nfrom = \"Ravi\"\n"))
    }

    @Test
    fun aPhoneMayRingForAsLongAsThePlayerThinks() {
        val bound = compile(choice(ANSWER, DECLINE, MESSAGE, "at = \"Bajne\"\ncall = \"ringout\"", rule = "ring = 1"))
        assertEquals(emptyList(), bound.errors)
        val two = "at = \"Ravi\"\n[[choice.option]]\nat = \"Uthao\"\ncall = \"answer\""
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused("[[choice]]\n$two\n"))
    }

    @Test
    fun eachOptionHasOneRoleOfItsOwn() {
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(choice(ANSWER, DECLINE, RING_OUT)))
        val twice = choice(ANSWER, "at = \"Mat\"\ncall = \"answer\"", MESSAGE, RING_OUT)
        assertEquals(listOf(ProblemCode.BIND_DUPLICATE_KEY), refused(twice))
        val unknown = choice(ANSWER, "at = \"Mat\"\ncall = \"ignore\"", MESSAGE, RING_OUT)
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(unknown))
    }

    @Test
    fun aMessageIsSentAsTextOrItIsNone() {
        val silent = choice(ANSWER, DECLINE, "at = \"Baad\"\nsay = false\ncall = \"message\"", RING_OUT)
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(silent))
    }

    /** A chat line in between has stopped the ring. The roles would stand on a phone that lies there quietly. */
    @Test
    fun aRoleStandsOnlyWhereThePhoneRings() {
        val roles = choice(ANSWER, DECLINE, MESSAGE, RING_OUT)
        val ring = "* Incoming voice call · Ravi\n"
        for (instead in listOf("", "* Calling · Ravi · ringing\n", "${ring}15:10 Ravi: Utha na.\n")) {
            val quiet = fixture.compile(SCRIPT.replaceFirst(ring, instead), roles, CallFixture.CALLS_APP)
            assertTrue(ProblemCode.BIND_INVALID in quiet.errors.map { it.code }, instead)
        }
        // Two roads may ask in their own words about the same ring.
        val asked = SCRIPT.substringAfter(ring).substringBefore("% IF UTHAYA")
        val again = asked.replace("Ravi phone", "Phir Ravi phone")
        val twice = "% IF PEHLE | he knows\n$asked% END\n% IF BAAD | he does not\n$again% END\n"
        val roads = SCRIPT.replace(asked, twice).replace("15:10 Ravi: Pahunch gaye?\n", FORK)
        val bound = fixture.compile(roads, roles + roles.replace("\"Ravi\"", "\"Phir\""), CallFixture.CALLS_APP)
        assertEquals(emptyList(), bound.errors)
    }

    @Test
    fun aRingIsNotAnsweredWithAThing() {
        val pins = "+ P01 | Chabi | Neeche.\n+ P02 | Chitthi | Upar.\n* Incoming voice call"
        val asked = SCRIPT.replaceFirst("* Incoming voice call", pins).replace("- [ok] Mat", "- [pin P02 x] Mat")
        val proof =
            asked
                .replace(
                    "- [ok] Uthao",
                    "- [pin P01] Uthao",
                ).lines()
                .filterNot { "Baad" in it || "Bajne" in it }
        val roles = choice(ANSWER, DECLINE, rule = "")
        val said = fixture.compile(proof.joinToString("\n"), "\n$roles", CallFixture.CALLS_APP).errors.single()
        assertEquals(ProblemCode.BIND_INVALID to SECOND_LINE, said.code to said.ref?.line)
        assertContains(said.message, "A ringing phone is answered with a word")
    }

    @Test
    fun onlyARingRunsOutAndItIsTheOnlyClock() {
        val all = arrayOf(ANSWER, DECLINE, MESSAGE, RING_OUT)
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(choice(*all, rule = "")))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(choice(*all, rule = "ring = 6\ndeadline = 10")))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(choice(*all, rule = "ring = 0")))
    }

    @Test
    fun aHandCallsWhereTheStoryDialsAndThePhoneCan() {
        val bound = compile(HAND)
        assertEquals(emptyList(), bound.errors)
        val dial = bound.pack.ops.indexOfFirst { (it as? Op.Sys)?.event?.kind == "call.dialing" }
        assertEquals(JsonPrimitive("call"), bound.pack.direction.getValue("stage.$dial")["hand"])
        assertNull(bound.pack.direction["stage.${dial.inc()}"])
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(HAND.replace("Calling", "Incoming")))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(HAND.replace("\"call\"", "\"tap\"")))
        assertEquals(listOf(ProblemCode.BIND_INVALID), refused(HAND, apps = ""))
        val stranger = fixture.compile(SCRIPT.replace("Calling · Ravi", "Calling · Kavya"), HAND, CallFixture.CALLS_APP)
        assertEquals(listOf(ProblemCode.BIND_INVALID), stranger.errors.map { it.code })
    }

    /** The ring and the ways to answer it, for [CallRefusalsTest] too. */
    internal companion object {
        fun choice(
            vararg options: String,
            rule: String = RINGS,
        ): String = "[[choice]]\nat = \"Ravi\"\n$rule\n" + options.joinToString("") { "[[choice.option]]\n$it\n" }

        const val SECOND_LINE = 2
        const val SIX = 6
        const val RINGS = "ring = 6"
        const val EIGHTEEN_SECONDS = 18
        const val ANSWER = "at = \"Uthao\"\ncall = \"answer\""
        const val DECLINE = "at = \"Mat\"\ncall = \"decline\""
        const val MESSAGE = "at = \"Baad\"\nsay = true\ncall = \"message\""
        const val RING_OUT = "at = \"Bajne\"\ncall = \"ringout\""
        const val HAND = "[[stage]]\nat = 'event(\"Calling\")'\nhand = \"call\"\n"
        const val FORK =
            "15:10 Ravi: Pahunch gaye?\n? Reply\n- [ok] Haan => Ravi: \"Achha.\" {PEHLE}\n- [ok] Nahi => Ravi: \"Achha.\" {BAAD}\n"
        val roles = listOf("answer", "decline", "message", "ringout")
        val SCRIPT =
            """
            = EP 1 | Ek | 2 Jan 2030 | Phone bajta hai aur koi jaldi se utha leta hai.
            @ Ravi
            15:10 Ravi: Pahunch gaye?
            * Incoming voice call · Ravi
            ? Ravi phone kar raha hai.
            - [ok] Uthao => Phone kaan par hai. {UTHAYA}
            - [ok] Mat uthao => Phone chup hai. {CHHODA}
            - [ok] Baad mein baat karte hain. => Phone chup hai. {CHHODA}
            - [ok] Bajne do => Phone chup hai. {CHHODA}
            % IF UTHAYA | the call is answered
            @ CALL · Ravi
            15:11 Ravi: Kahan ho?
            * Voice call ended · Ravi · 0 min 05 sec
            % END
            % IF CHHODA | the phone falls silent
            * Missed voice call · Ravi · 15.11
            % END
            * Calling · Ravi · ringing
            * Voice call ended · Ravi · 0 min 05 sec
            ! Kal.
            """.trimIndent()
    }
}

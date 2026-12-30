package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Rules of P52.09 to P52.12 that a second agent broke without any phone test going red. */
@Suppress("MagicNumber")
internal class PhoneGuardsTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! Later"

    /** P52.09. What title.toml says of its colours is told there and not once more for every phone. */
    @Test
    fun aPaleTitleIsToldOnce() {
        val ash = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n[phone.profile]\nbattery = 9\n"
        val root = rig.source(MORNING + end, ash).titleDir
        val title = root.resolve("title.toml")
        val pale = "\n[phone.tokens]\nsurface0 = \"#FFFFFF\"\nonSurfaceHigh = \"#FFFFFF\"\n"
        Files.writeString(title, Files.readString(title) + pale)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val problems = Emitter.prepare(source, CompileOptions()).compilation.problems
        assertEquals(emptyList(), problems.filter { it.ref?.file == "book/phones.toml" })
    }

    /** P52.09. The apps of a phone are those of title.toml. */
    @Test
    fun aPhoneHoldsTheAppsOfTheTitle() {
        fun dock(app: String) =
            rig.errors(
                MORNING + end,
                "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n[phone.profile]\ndock = [\"$app\"]\n",
            )
        assertEquals(emptyList(), dock("chat"))
        assertEquals(ProblemCode.BIND_INVALID to 5, dock("chess").single().let { it.code to it.ref?.line })
    }

    /** P52.10. At the other end of a call is one person, by whichever of their names they are rung. */
    @Test
    fun aCallKeepsItsLineUnderAnotherName() {
        val cast =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kit', name = 'Kit', aliases = ['Kitty'] },
            ]
            """
        val call =
            "@ CALL · Kit\n09:01 Kit: Hello.\n@ CALL · Kitty\n09:02 Kit: Still here.\n" +
                "* Voice call ended · Kit · 1 min 10 sec\n"
        val (title, pack) = rig.played("# PHONE: Ash, from 09:00\n$call$end", cast = cast)
        val entered = pack.ops.filterIsInstance<Op.Enter>().mapNotNull { (it.context as? OpContext.InThread)?.id }
        val line = title.cast.threads.single { it.id == entered.distinct().single() }
        assertEquals(ThreadKind.CALL to listOf("kit"), line.kind to line.members.map { it.value })
    }

    /** P52.10. Whoever writes first opens the chat, and a question below it needs no heading. */
    @Test
    fun aMessageOpensTheChatForTheQuestionBelow() {
        val back = "# PHONE: Kit, from 09:05\n@ Ash\n09:06 Ash: Here.\n# PHONE: Ash, from 09:10\n09:11 Kit: Now.\n"
        assertEquals(emptyList(), rig.errors("$MORNING$back$REPLY$end"))
    }

    /** P52.10. The phone stays and the hand is another one: that is a change too. */
    @Test
    fun aPhoneThatIsTakenAwayInTheHandIsARow() {
        val (_, pack) = rig.played("$MORNING# PHONE: Ash, held by Kit, from 09:05\n@ Nana\n09:06 Nana: Hi.\n$end")
        val rows = pack.ops.filterIsInstance<Op.Sys>().filter { it.event.kind == StoryEvents.HANDOVER }
        assertEquals(listOf(mapOf("phone" to "ash", "holder" to "kit")), rows.map { it.event.fields })
    }

    /** P52.10. An episode may begin on a phone that somebody else holds. */
    @Test
    fun theFirstHandIsNotAlwaysTheOwners() {
        val (_, pack) = rig.played("# PHONE: Kit, held by Ash, from 09:00\n@ Nana\n09:01 Nana: Hi.\n$end")
        val turns = assertNotNull(PhoneTurns.TABLE.of(pack))
        assertEquals("kit" to "ash", turns.phone.value to turns.holder.value)
    }

    /** P52.11. "Again" may go back by nothing at all. */
    @Test
    fun theSameMinuteAgainIsThisMinute() {
        val again = "# PHONE: Kit, from 09:01, the same morning again\n@ Ash\n09:02 Ash: Here.\n$end"
        assertEquals(emptyList(), rig.errors(MORNING + again))
    }

    /** P52.11. A title on one phone is told nothing new about its roads. */
    @Test
    fun aRoadOnOnePhoneKeepsItsSilence() {
        val road = "@ Kit\n09:01 Kit: Look.\n$REPLY% IF SEEN | yes\n08:50 Kit: Back.\n% END\n09:02 Kit: Now.\n$end"
        val codes = rig.problems(road).map { it.code }
        assertEquals(emptyList(), codes.filter { it == ProblemCode.SEMANTIC_CLOCK_BACK })
    }

    /** P52.12. An end without its beginning, and what only a hand can do, are told at their line. */
    @Test
    fun aBlockHoldsOnlyWhatCame() {
        val alone = rig.errors("# PHONE: Ash, from 09:10\n@ Kit\n09:11 Kit: Now.\n# AWAY END\n$end").single()
        assertEquals(5, alone.ref?.line)
        assertContains(alone.message, "no '# AWAY:' above")
        for (line in listOf("* You are at the gate", "* Files wants permission · Contacts")) {
            val block = "# AWAY: 09:00 to 09:05\n@ Kit\n09:01 Kit: Look.\n$line\n# AWAY END\n@ Kit\n09:11 Kit: Now.\n"
            val lived = rig.errors("# PHONE: Ash, from 09:10\n$block$end").first()
            assertEquals(6, lived.ref?.line, line)
            assertContains(lived.message, "while the phone lies away")
        }
    }
}

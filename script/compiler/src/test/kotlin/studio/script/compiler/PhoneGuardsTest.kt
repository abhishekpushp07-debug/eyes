package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.compiler.bind.Overrides
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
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

    /** P52.10. "Ash Kumar" is not "You Kumar", and what stands between quotes is nobody's name. */
    @Test
    fun aNameThatBeginsLikeTheOwnersStaysWhole() {
        val cast =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kumar', name = 'Ash Kumar' },
            ]
            threads = [{ id = 'home', written = 'GROUP · Home', title = 'Home', kind = 'GROUP', host = 'chat', members = ['ash', 'kumar'] }]
            """
        val words = "She wrote. Ash is typing… all day"
        val (_, pack) =
            rig.played(
                "# PHONE: Ash, from 09:00\n@ GROUP · Home\n* Ash removed Ash Kumar\n* Ash added Ash Kumar\n" +
                    "? Reply\n- [ok] Yes => Ash Kumar: \"$words\"\n- [ok] No => Ash Kumar: \"No.\"\n$end",
                cast = cast,
            )
        val row = mapOf("actor" to "You", "target" to "Ash Kumar")
        assertEquals(listOf(row, row), pack.ops.filterIsInstance<Op.Sys>().map { it.event.fields })
        val said =
            pack.interactions
                .single()
                .options
                .first()
                .outcome
                .filterIsInstance<Op.Say>()
                .single()
        assertEquals("kumar" to words, said.from.value to (said.body as Body.Text).text)
    }

    /** P52.11. Two chapters are compared on the roads that lead through both, and the first one is not forgotten in the third. */
    @Test
    fun whatAPhoneHasShownInAnyChapterCountsOnItsRoads() {
        fun kit(from: String) = "# PHONE: Kit, from $from\n@ Ash\n${from.dropLast(1)}1 Ash: Look.\n"
        val first = "$MORNING$REPLY% IF SEEN | yes\n${kit("20:00")}% END\n$end"

        fun faults(vararg later: String): List<Pair<String?, Int?>> {
            val source = rig.chapters(first, "= EP 2 | Two | 1 Jan 2030 | Again.\n${later.first()}$end")
            val title = source.titleDir.resolve("title.toml")
            val two = "file = 'e2.story' }"
            val more = later.drop(1).indices.map { it + 3 }
            val rows = more.joinToString("") { ", { id = 'e$it', number = $it, file = 'e$it.story' }" }
            Files.writeString(title, Files.readString(title).replace(two, two + rows))
            for (number in more) {
                val script = "= EP $number | More | 1 Jan 2030 | Again.\n${later[number - 2]}$end\n"
                Files.writeString(source.titleDir.resolve("seasons/s1/e$number.story"), script)
            }
            val whole = assertNotNull(ManifestReader.read(source.titleDir).getOrNull())
            return Emitter
                .prepare(whole, CompileOptions())
                .compilation.problems
                .filter { it.code == ProblemCode.STORY_PHONE_CLOCK }
                .map { it.ref?.file to it.ref?.line }
        }

        fun on(
            road: String,
            from: String,
        ) = "# PHONE: Nana, from $from\n@ Ash\n$from Ash: Hi.\n% IF $road | road\n${kit(from)}% END\n"
        assertEquals(emptyList(), faults(on("-SEEN", "09:30")))
        assertEquals(listOf<Pair<String?, Int?>>("seasons/s1/e2.story" to 6), faults(on("SEEN", "09:30")))
        val third = "seasons/s1/e3.story" to 6
        assertEquals(listOf<Pair<String?, Int?>>(third), faults(on("-SEEN", "09:30"), on("SEEN", "09:40")))
    }

    /** P52.12. Either copy may be the one that stands behind an IF. A visit behind an IF brings its copy with it. */
    @Test
    fun aCopyMayNotBeMissingWhereItsPhoneIsInTheHand() {
        val mark = "# SAME: M0101\n"
        val away = "# PHONE: Kit, from 09:10\n# AWAY: 09:00 to 09:09\n@ Ash\n"
        val back = "# AWAY END\n@ Ash\n09:11 Ash: Now.\n"
        val got = "$MORNING$REPLY${mark}09:06 Kit: Coming.\n"
        val sent = "${mark}09:06 ME: Coming.\n"
        val late = rig.errors("$got$away% IF SEEN | yes\n$sent% END\n$back$end").single()
        assertEquals(ProblemCode.STORY_SAME_MESSAGE_DIFFERS to 15, late.code to late.ref?.line)
        assertEquals(emptyList(), rig.errors("$got% IF SEEN | yes\n$away$sent$back% END\n@ Kit\n09:12 Kit: On.\n$end"))
    }

    /** P52.12. With more forms than anybody counts, all of it may still be pointed at on the other phone. */
    @Test
    fun manyCopiesMayAllBePointedAtOnTheOtherPhone() {
        fun words(who: String) = (1..7).joinToString("") { "# SAME: M%04d\n09:%02d $who: Word $it.\n".format(it, it) }
        val kit = "# PHONE: Kit, from 09:20\n# AWAY: 09:00 to 09:19\n@ Ash\n${words("ME")}# AWAY END\n@ Ash\n"
        val source = rig.source("# PHONE: Ash, from 09:00\n@ Kit\n${words("Kit")}${kit}09:21 Ash: Now.\n$end")
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val episode = tree.episodes.single()
        val answer = assertNotNull(episode.ast).items.first().ref

        fun asked(chat: String) =
            Target.Sequence((1..7).map { Target.Message(ThreadId(chat), "Word $it.") }, openTail = true)
        val overrides = Overrides(targets = mapOf(answer to listOf(asked("kit-ash"))))
        val forms = SameMessages(episode, tree.resolved.contexts).widen(overrides).targets[answer]
        assertEquals(listOf(asked("kit-ash"), asked("ash-kit")), forms)
    }
}

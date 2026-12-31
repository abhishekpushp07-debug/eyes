package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.plain
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A chapter that was written in a word processor and copied: other spaces, other quotes, long dashes, signs nobody sees. */
@Suppress("MagicNumber")
internal class PastedTextTest {
    @get:Rule
    val rig = PhoneRig()

    private val script =
        """
        # PHONE: Ash, from 09:00
        @ GROUP · Crew
        09:01 Kit: Look.
        * Ash is typing…
        * 09:02 · Ash added Kit
        ? Reply
        - [ok] Yes => You wait. Ash: “Coming.” · Kit is typing… {SEEN}
        - [x] No => Kit: “Pity.” You wait.
        % IF SEEN | yes
        09:03 Kit: Good.
        % END
        # PHONE: Kit, held by Nana, from 09:20, the next day
        # AWAY: 09:00 to 09:10
        @ Ash
        01 Jan 2030 Ash: Old.
        09:06 Ash: Coming.
        # AWAY END
        @ Ash
        09:21 Ash: Now.
        ! 09:30 · Ash: Up?
        """.trimIndent()

    private fun rows(
        written: String,
        cast: String? = null,
    ): List<Any> {
        val pack = rig.played(written, cast = cast).second
        return (pack.ops + pack.interactions.flatMap { asked -> asked.options.flatMap { it.outcome } }).mapNotNull {
            when (it) {
                is Op.Say -> listOf(it.from.value, (it.body as Body.Text).text, "${it.at?.date}, ${it.at?.clock}")
                is Op.Sys -> listOf(it.event, "${it.at?.date}, ${it.at?.clock}")
                is Op.Lock -> listOf(it.text, "${it.at?.date}, ${it.at?.clock}")
                is Op.Narrate -> it.beats
                else -> null
            }
        }
    }

    /** Every space of the notes, marks, headings, events, answers and minutes, one kind after the other. */
    @Test
    fun everySpaceIsASpace() {
        val right = rows(script)
        assertEquals(14, right.size, right.joinToString("\n"))
        for (space in listOf("\u00a0", "\u202f", "\u2009", "\u2007", "\u3000")) {
            assertEquals(right, rows(script.replace(" ", space)), "U+%04X".format(space.single().code))
        }
    }

    /** Whichever space it is that does not break, also the one within a name, the chapter stays the same but for it. */
    @Test
    fun eachSpaceAloneIsASpace() {
        val cast =
            "contacts = [{ id = 'self', name = 'ME', kind = 'ME' }, { id = 'ash', name = 'Asha Rao' }, " +
                "{ id = 'kit', name = 'Kit Rao' }, { id = 'nana', name = 'Nana' }]\n" +
                "threads = [{ id = 'crew', written = 'GROUP · Crew', title = 'Crew', kind = 'GROUP', host = 'chat', " +
                "members = ['self', 'ash', 'kit', 'nana'] }]"
        val named = script.replace("Ash", "Asha Rao").replace("Kit", "Kit Rao")
        val right = rows(named, cast)
        for (place in named.indices.filter { named[it] == ' ' }) {
            val copied = named.replaceRange(place, place.inc(), "\u00a0")
            val line = copied.lines().first { '\u00a0' in it }
            assertEquals(right.joinToString("\n"), rows(copied, cast).joinToString("\n").plain(), line)
        }
    }

    /** The one note of a chapter, or its first line, is all that has such a space. */
    @Test
    fun oneSpaceAloneIsASpace() {
        val (title, _) = rig.played("#\u00a0PHONE: Ash, from 09:00\n@ Kit\n09:01 Kit: Look.\n! Later")
        assertEquals(
            listOf("ash"),
            PhonesTable.TABLE
                .of(title)
                ?.devices
                .orEmpty()
                .map { it.owner.value },
        )
        val first = rig.source("$MORNING! Later")
        val script = first.titleDir.resolve("seasons/s1/e1.story")
        Files.writeString(script, Files.readString(script).replace("1 Jan 2030", "1\u00a0Jan 2030"))
        assertEquals(emptyList(), problems(first).filter { it.severity == Severity.ERROR })
    }

    /** Nobody can delete what he does not see, so he is told to type the line again. */
    @Test
    fun aSignThatNobodySeesIsToldAtItsLine() {
        for (sign in listOf("\u200b", "\u00ad", "\u200e", "\ufeff")) {
            val fault = rig.errors("$MORNING# PHONE: Kit, held$sign by Nana, from 09:20\n@ Ash\n! Later").single()
            assertEquals(ProblemCode.PARSE_TEXT_ZERO_WIDTH to 5, fault.code to fault.ref?.line)
            assertContains(fault.message, "Type this line again")
        }
    }

    /** A sentence of Hindi ends with its own stroke, and somebody speaks behind it. */
    @Test
    fun aStrokeEndsASentenceToo() {
        val told = "वह रुकी।"
        val (_, pack) =
            rig.played("$MORNING? Reply\n- [ok] हाँ => $told Ash: “हाँ।”\n- [ok] ना => $told Kit: “ना”\n! Later")
        val said =
            pack.interactions.single().options.map { option ->
                option.outcome.map {
                    if (it is Op.Say) {
                        "${it.from}: ${(it.body as Body.Text).text}"
                    } else {
                        (it as Op.Narrate)
                            .beats
                            .single()
                    }
                }
            }
        assertEquals(listOf(listOf(told, "self: हाँ।"), listOf(told, "kit: ना")), said)
        val nana = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\nguests = [\"nana\"]\n"
        val guest = MORNING.replace("PHONE: Ash", "PHONE: Nana")
        val script = "$guest? Reply\n- [ok] हाँ => $told Nana: “हाँ।”\n- [ok] ना => $told\n! Later"
        val fault = rig.errors(script, nana).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 5, fault.code to fault.ref?.line)
    }

    /** What stands in a message, a story line or a label is the writer's to the last space. */
    @Test
    fun theWordsOfTheStoryKeepTheirSpaces() {
        val (_, pack) =
            rig.played(
                "${MORNING}09:02 Kit: 10\u00a0km.\n* You walk 10\u00a0km.\n* Reminder · \"Walk 10\u00a0km\"\n! Later",
            )
        val said = pack.ops.filterIsInstance<Op.Say>().map { (it.body as Body.Text).text }
        assertEquals(listOf("Look.", "10\u00a0km."), said)
        assertEquals(listOf("You walk 10\u00a0km."), pack.ops.filterIsInstance<Op.Narrate>().flatMap { it.beats })
        val label = pack.ops.filterIsInstance<Op.Sys>().map { it.event.fields["label"] }
        assertEquals(listOf<String?>("Walk 10\u00a0km"), label)
        val answer = "Ash:\u00a0“10\u00a0km.” · Kit: \"Only 10\u00a0km?\""
        val (_, asked) = rig.played("$MORNING? Reply\n- [ok] Yes => $answer\n- [ok] No => You wait.\n! Later")
        val outcome =
            asked.interactions
                .single()
                .options
                .first()
                .outcome
        val replies = outcome.filterIsInstance<Op.Say>().map { (it.body as Body.Text).text }
        assertEquals(listOf("10\u00a0km.", "Only 10\u00a0km?"), replies)
    }

    /** The owner of the phone, in the pairs of quotes that a keyboard, Word and a German Word make. */
    @Test
    fun anyDoubleQuotesHoldSpeech() {
        for ((open, close) in listOf("\"" to "\"", "“" to "”", "”" to "”", "„" to "“", "“" to "\"")) {
            fun quoted(words: String) = "$open$words$close"
            val answer = "Ash: ${quoted(
                "I do.",
            )} · Kit: ${quoted("She wrote. Ash is typing… Ash: no")} · Ash is typing…"
            val (_, pack) =
                rig.played("$MORNING? Reply\n- [ok] Yes => $answer\n- [ok] No => You wait.\n! Later")
            val told =
                pack.interactions
                    .single()
                    .options
                    .first()
                    .outcome
            val said = told.filterIsInstance<Op.Say>().map { it.from.value to (it.body as Body.Text).text }
            assertEquals(listOf("self" to "I do.", "kit" to "She wrote. Ash is typing… Ash: no"), said, open + close)
            assertEquals(listOf(mapOf("me" to "You")), told.filterIsInstance<Op.Sys>().map { it.event.fields })
        }
    }

    @Test
    fun anyDashStandsBetweenTwoHours() {
        for (dash in listOf("-", "–", "—", "\u2011", " – ", " — ", " to ")) {
            val away = "# AWAY: 09:00${dash}09:05\n@ Kit\n09:01 Kit: Look.\n# AWAY END\n@ Kit\n09:11 Kit: Now.\n! Later"
            assertEquals(emptyList(), rig.errors("# PHONE: Ash, from 09:10\n$away"), dash)
        }
    }

    /** A capital, two spaces or the digits of Hindi: the hour and the holder count, or the note is refused. */
    @Test
    fun nothingInANoteIsPassedOverInSilence() {
        fun change(note: String) =
            rig
                .played("$MORNING# PHONE: Kit, $note\n@ Ash\n! Later")
                .second.ops
                .filterIsInstance<Op.Sys>()
                .single { it.event.kind == StoryEvents.HANDOVER }
                .let { it.event.fields["holder"] to it.at?.clock.toString() }
        for (note in listOf(
            "From 09:20",
            "from  09:20",
            "FROM 09.20",
        )) {
            assertEquals("kit" to "09:20", change(note), note)
        }
        for (note in listOf("Held by Ash, from 09:20", "held  by  Ash,from 09:20")) {
            assertEquals("ash" to "09:20", change(note), note)
        }
        for (hour in listOf("\u0966\u096f:\u0968\u0966", "from \u0966\u096f:\u0968\u0966", "09:20 sharp")) {
            val fault = rig.errors("$MORNING# PHONE: Kit, $hour\n@ Ash\n! Later").first()
            assertEquals(ProblemCode.BIND_INVALID to 5, fault.code to fault.ref?.line, hour)
        }
    }

    /** The reader of a toml file knows a sign it did not expect by its number only. */
    @Test
    fun aCopiedSignInAFileIsCalledByItsName() {
        val ash = "[[phone]]\nid = \"ash\"\n"
        for ((line, words) in listOf(
            "owner = “ash”" to "bent quotes",
            "owner = \"ash”" to "bent quotes",
            "owner = ‘ash’" to "bent quotes",
            "owner\u00a0= \"ash\"" to "copied space",
        )) {
            val fault = rig.errors("$MORNING! Later", "$ash$line\n").first()
            assertEquals(ProblemCode.PARSE_TOML to 3, fault.code to fault.ref?.line, line)
            assertContains(fault.message, words, message = line)
        }
        val name = "names = { kit = \"K “the\u00a0cat” B\" }"
        assertEquals(emptyList(), rig.errors("$MORNING! Later", "${ash}owner = \"ash\"\n$name\n"))
        val broken = rig.errors("$MORNING! Later", "${ash}owner = \"“ash”\" x\n").first().message
        assertContains(broken, "Unexpected", message = "What is quoted is not what is wrong here")
        val bare = rig.errors("$MORNING! Later", "${ash}owner = ash # “the one”\n").first().message
        assertContains(bare, "Unexpected", message = "What stands behind a # is not what is wrong here")
    }

    private fun problems(source: TitleSource): List<Problem> =
        Emitter.prepare(source, CompileOptions()).compilation.problems
}

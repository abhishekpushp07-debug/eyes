package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.lang.reflect.Modifier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ONCE = 1
private const val TWICE = 2
private const val SOME_DAY = 20_000
private const val SOME_LINE = 41
private const val CUT = 20

class PanelFileTest {
    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val at = PanelLine(season = ONCE, episode = TWICE, line = SOME_LINE, edition = SOME_DAY)
    private val day = PanelDay(SOME_DAY)
    private val left = PanelRecord.Left(at, day)
    private val stop = PanelRecord.Stop(at, day, Away.DAY)
    private val everyKind =
        listOf(
            left,
            stop,
            PanelRecord.Stop(at, day, Away.LONGER),
            PanelRecord.Miss(at, day, MissKind.OPTION, nth = ONCE, option = TWICE),
            PanelRecord.Miss(at, day, MissKind.TYPED, nth = TWICE),
            PanelRecord.Solved(at, day, hint = ONCE),
            PanelRecord.Lost(at, day),
            PanelRecord.Lost(at, day, LostWhy.TOO_MUCH),
            PanelRecord.Answer(at, day, AfterQuestion.HARDEST, AfterAnswer.PEOPLE),
            PanelRecord.Answer(at, day, AfterQuestion.REMEMBER),
            PanelRecord.Broken(at, day, BrokenHow.FELL),
            PanelRecord.Finished(at, day),
        )
    private val yes = PanelYes(promise = ONCE, counts = ONCE)
    private val file = PanelFile(mark, yes, everyKind)

    @Test
    fun everyKindIsWrittenAndReadBack() {
        assertEquals(PanelRecord::class.java.permittedSubclasses.toSet(), everyKind.map { it.javaClass }.toSet())
        assertEquals(file, PanelFile.read(file.text()))
        val handed = file.copy(yes = yes.copy(day = day), paper = PanelPaper(day))
        assertEquals(handed, PanelFile.read(handed.text(day)))
        val grown = everyKind.fold(file.copy(records = emptyList()).text()) { text, next -> text + file.lineFor(next) }
        assertEquals(file, PanelFile.read(grown))
        assertEquals(
            """{"kind":"stop","at":{"season":1,"episode":2,"line":41,"edition":20000},"day":"2024-10-04","away":"day"}""",
            assertNotNull(file.lineFor(stop)).trim(),
        )
    }

    @Test
    fun aHalfWrittenLastLineIsDroppedAndTheNextOneIsWhole() {
        val half = file.text().dropLast(CUT)
        val read = assertNotNull(PanelFile.read(half))
        assertEquals(everyKind - everyKind.last(), read.records)
        assertEquals(file.skipped, read.skipped)
        val after = assertNotNull(PanelFile.read(half + file.lineFor(everyKind.last())))
        assertEquals(everyKind, after.records)
        assertEquals(ONCE, after.skipped)
    }

    @Test
    fun whatALaterVersionWritesIsSkippedAndCounted() {
        val newKind = "\n" + """{"kind":"danced","at":{"season":1},"day":"2024-10-04"}"""
        val newAway = file.lineFor(stop).orEmpty().replace("\"day\"}", "\"week\"}")
        val newField = file.lineFor(left).orEmpty().replace("\"day\":", "\"mood\":3,\"day\":")
        val read = assertNotNull(PanelFile.read(file.text() + newKind + newAway + newField))
        assertEquals(everyKind + left, read.records)
        assertEquals(TWICE, read.skipped)
        assertNull(PanelFile.read(file.text().substringAfter('\n')))
        assertNull(PanelFile.read(""))
    }

    @Test
    fun withoutTheYesForCountsNothingIsWritten() {
        for (other in listOf(PanelYes(), PanelYes(promise = ONCE), PanelYes(promise = ONCE, road = ONCE))) {
            val silent = file.copy(yes = other)
            assertTrue(everyKind.all { silent.lineFor(it) == null })
            assertEquals(emptyList(), assertNotNull(PanelFile.read(silent.text())).records)
        }
        val takenBack = file.text() + PanelFile.lineFor(PanelYes(promise = ONCE))
        assertNull(assertNotNull(PanelFile.read(takenBack)).yes.counts)
    }

    @Test
    fun hisOwnWordsGoOnlyWhenHeTicksThem() {
        val kept = PanelWords(at, day, "Not for you \"yet\"\n{")
        val given = PanelWords(at, day, "For you", ticked = true)
        val notes = PanelFile.lineFor(kept) + PanelFile.lineFor(given)
        assertEquals(listOf(kept, given), PanelFile.readWords(notes))
        val text = file.copy(words = PanelFile.readWords(notes)).text()
        assertFalse("yet" in text)
        assertEquals(listOf(given), assertNotNull(PanelFile.read(text)).words)
    }

    /** Whoever writes by hand that the hardest thing was "yes" stands in no count. */
    @Test
    fun anAnswerToAnotherQuestionIsNone() {
        val right = PanelRecord.Answer(at, day, AfterQuestion.HARDEST, AfterAnswer.PEOPLE)
        val wrong = file.lineFor(right).orEmpty().replace("who is who", "yes")
        val read = assertNotNull(PanelFile.read(file.text() + wrong))
        assertEquals(everyKind, read.records)
        assertEquals(ONCE, read.skipped)
    }

    /** The same for what stands around them: the first line, his yes and his own words, sign for sign. */
    @Test
    fun noTimeAndNoNameStandsAroundTheRecords() {
        val words = PanelWords(at, day, "For you", ticked = true)
        val bare = PanelFile(mark, PanelYes(ONCE, ONCE, ONCE, day), words = listOf(words))
        val place = """{"season":1,"episode":2,"line":41,"edition":20000}"""
        assertEquals(
            """
            {"kind":"panel","format":1,"mark":"${mark.value}","handed":"2024-10-04"}
            {"kind":"yes","promise":1,"counts":1,"road":1,"day":"2024-10-04"}
            {"kind":"words","at":$place,"day":"2024-10-04","text":"For you","ticked":true}
            """.trimIndent(),
            bare.text(day),
        )
    }

    /** A new field has to be added here by hand, by somebody who has asked himself what it could give away. */
    @Test
    fun noFieldCanHoldATimeANameOrAWordOfTheStory() {
        val fields = PanelRecord::class.java.permittedSubclasses.flatMap(::fieldsOf) + fieldsOf(PanelLine::class.java)
        val numbers = fields.filter { it.type == Int::class.javaPrimitiveType || it.type == Int::class.javaObjectType }
        val rest = fields - numbers.toSet()
        assertEquals(setOf("season", "episode", "line", "edition", "day", "nth", "option", "hint"), numbers.names())
        assertTrue(rest.all { it.type.isEnum || it.type == PanelLine::class.java }, rest.toString())
        assertEquals(setOf("at", "away", "how", "why", "question", "answer"), rest.names())
    }

    private fun fieldsOf(type: Class<*>) = type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }

    private fun List<java.lang.reflect.Field>.names() = map { it.name }.toSet()
}

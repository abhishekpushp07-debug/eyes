package studio.panel

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.EndingId
import studio.script.model.seal.BuildMark
import java.io.File
import java.nio.file.Files
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class SaidOfEndingTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val home = EndingId("home")
    private val adrift = EndingId("adrift")
    private val random = Random(FIVE.toLong())
    private val epilogue = SeasonPeople.EPILOGUE
    private val book =
        listOf("Asha Rao", "मीनू", "Jo ", "Zoe\u0308 of (Ine").fold(PanelBook()) { book, name ->
            val phone = if ("(" in name) " " else "Pixel 6a"
            val invited =
                book.invite(name, phone, PanelLanguage.ENGLISH, PanelDay(FIVE)) {
                    ByteArray(it).also(random::nextBytes)
                }
            assertNotNull(invited)
        }

    private fun words(
        text: String,
        episode: Int = SeasonPeople.EPISODES,
        ticked: Boolean = true,
    ) = PanelWords(SeasonPeople.at(episode), PanelDay(SeasonPeople.TODAY), text, ticked)

    private fun file(
        vararg words: PanelWords,
        mark: BuildMark = SeasonPeople.mark(),
    ) = PanelFile(mark, SeasonPeople.yes, words = words.toList())

    private fun said(
        files: List<PanelFile>,
        ending: (Int) -> EndingId = { home },
    ): SaidOfEnding {
        val reached = files.withIndex().associate { (index, file) -> file.mark to ending(index) }
        return SaidOfEnding.of(files, reached, SeasonPeople.last)
    }

    private fun SaidOfEnding.written(book: PanelBook = this@SaidOfEndingTest.book): Map<String, List<String>> {
        file(temp.root, book)
        val files = File(temp.root, "said-of-endings").listFiles().orEmpty()
        return files.associate { it.name to it.readLines() }
    }

    private fun List<String>.texts() =
        map { Json.parseToJsonElement(it).jsonObject }.map { it.getValue("text").jsonPrimitive.content }

    /** Which file was copied last says nothing, and with every copy it is another one. */
    @Test
    fun theFileHeHandedInLastHoldsInBothOrders() {
        val old = file(words("gravel")).copy(paper = PanelPaper(PanelDay(FIVE)))
        val new = old.copy(words = emptyList(), paper = PanelPaper(PanelDay(FIVE.inc())))
        for (his in listOf(listOf(old, new), listOf(new, old))) assertEquals(emptyMap(), said(his).written())
        assertEquals(setOf("home.jsonl"), said(listOf(old)).written().keys)
    }

    @Test
    fun theFileHoldsADayAndTheWordsAndNothingThatNamesAPerson() {
        val door = book.guests.first().door
        val mark = door.mark.replace("-", "")
        val signed = "At 23:40:12 I cried. ASHA, Asha's phone (pixel 6a), $mark ${door.code} 9 PM"
        val files = listOf(file(words(signed)), file(words("मीनू ने कहा at ११:३० to Jo, a joke by Ashanti")))
        val rows = said(files).written().getValue("home.jsonl")
        assertEquals(
            listOf(
                """{"day":"1970-04-11","text":"At […] I cried. […], […]'s phone ([…]), […] […] […]"}""",
                """{"day":"1970-04-11","text":"[…] ने कहा at […] to […], a joke by Ashanti"}""",
            ),
            rows,
        )
        for (file in files) assertFalse(listOf(file.mark.value, file.mark.shown).any { it in rows.joinToString() })
    }

    @Test
    fun whatHeWritesInHisOwnWayIsCutToo() {
        val door = book.guests.first().door
        val typed =
            door.code
                .replace('0', 'o')
                .replace('1', 'l')
                .replace("-", " \u2013 ")
        val plain = "Natasha is one of us, 9 amazing days, 150000 tears, मीनूं"
        val texts =
            mapOf(
                "Asha Rao, Ine, Zo\u00eb and Zoe\u0308 of (Ine" to "[…], […], […] and […]",
                "late, at11:30pm or 10 o'clock" to "late, at[…] or […]",
                "$typed, call +555 010 0200" to "[…], call +[…]",
                plain to plain,
            )
        val written = said(texts.keys.map { file(words(it)) }).written().getValue("home.jsonl")
        assertEquals(texts.values.sorted(), written.texts())
    }

    @Test
    fun theOrderDoesNotTellWhoWroteWhat() {
        val early = words("so").copy(day = PanelDay(FIVE))
        val files = listOf(early, words("home"), words("far")).map { file(it) }
        val written = said(files).written()
        assertEquals(written, said(files.reversed()).written())
        assertEquals(listOf("so", "far", "home"), written.getValue("home.jsonl").texts())
    }

    @Test
    fun theCountForTheGateHoldsNoWords() {
        val five = List(FIVE) { file(words("I will miss $it")) }
        val more = List(FIVE) { file(words("Cold $it"), words("Later $it", epilogue)) }
        val said = said(five + more) { if (it < FIVE) home else adrift }
        assertEquals(mapOf(home to FIVE, adrift to FIVE + FIVE), said.counts)
        val people = SeasonPeople.people(FIVE, SeasonPeople.road("3 finished"))
        val reach = assertNotNull(SeasonPeople.reach(people))
        val report = Json.parseToJsonElement(reach.report("p75", "abc", "e1", said)).jsonObject
        val numbers = report.getValue("numbers").jsonObject.mapValues { it.value.jsonPrimitive.int }
        assertEquals("{players=5, ended=5, playing=0, said:home=5, said:adrift=10}", numbers.toString())
        assertFalse("miss" in report.toString())
    }

    @Test
    fun fewerThanFiveWritersGiveNoNumberAndHideTheOthers() {
        val files = List(FIVE + FIVE.dec()) { file(words("one $it"), words("two $it", epilogue)) }
        assertEquals(emptyMap(), said(files) { if (it < FIVE) home else adrift }.counts)
        assertEquals(mapOf(home to FIVE + FIVE), said(files.take(FIVE)).counts)
        assertEquals(emptyMap(), said(emptyList()).counts)
        assertEquals(emptyMap(), said(files.take(FIVE.dec()) + file(words("no", ticked = false))).counts)
    }

    @Test
    fun onlyTickedWordsAboutTheEndingOfAKnownRoadAreFiled() {
        val mark = SeasonPeople.mark()
        val later = words("another season").let { it.copy(at = it.at.copy(season = FIVE)) }
        val files =
            listOf(
                file(words("no", ticked = false), words("early", SeasonPeople.EPISODES.dec()), words("filed"), later),
                file(words("taken back"), mark = mark),
                file(mark = mark),
            )
        assertEquals(listOf("filed"), said(files).written().getValue("home.jsonl").texts())
        val stranger = SaidOfEnding.of(files, emptyMap(), SeasonPeople.last)
        assertEquals(emptyMap(), stranger.written(), "what was filed before is gone with him")
    }

    @Test
    fun aPathInsideTheRepositoryIsRefused() {
        val said = said(listOf(file(words("mine"))))
        val copy = temp.newFolder("copy")
        val inside = copy.resolve("notes").apply { mkdirs() }
        val outside = temp.newFolder("outside")
        val link = Files.createSymbolicLink(outside.toPath().resolve("link"), inside.toPath()).toFile()
        val linked = temp.newFolder("linked")
        Files.createSymbolicLink(linked.toPath().resolve("said-of-endings"), inside.toPath())
        // A second working copy has a file of this name and no folder.
        copy.resolve(".git").writeText("gitdir: elsewhere")
        val back = outside.resolve("../copy/notes")
        val ways = listOf(copy, copy.resolve("a/b"), back, link, link.resolve("a"), linked, File("."))
        for (way in ways) assertFailsWith<IllegalArgumentException>("$way") { said.file(way, book) }
        assertEquals(emptyList(), inside.list().orEmpty().toList())
        assertEquals(setOf(".git", "notes"), copy.list().orEmpty().toSet())
        val note = outside.resolve("said-of-endings/mine.txt").apply { parentFile.mkdirs() }
        note.writeText("the owner's own")
        said.file(outside, book)
        assertEquals("the owner's own", note.readText())
    }

    /** What lies behind his link may be anything. */
    @Test
    fun whoeverLeavesIsGoneFromThereAndTheOwnersOwnFilesStay() {
        val home = temp.root.resolve("said-of-endings")
        SaidOfEnding.forget(temp.root)
        said(listOf(file(words("mine")))).written()
        val note = home.resolve("mine.txt").apply { writeText("the owner's own") }
        SaidOfEnding.forget(temp.root)
        assertEquals(listOf(note), home.listFiles().orEmpty().toList())
        Files.delete(note.toPath())
        SaidOfEnding.forget(temp.root)
        assertFalse(home.exists())
        val far = temp.newFolder("far")
        Files.createSymbolicLink(home.toPath(), far.toPath())
        said(listOf(file(words("mine")))).written()
        SaidOfEnding.forget(temp.root)
        assertEquals(listOf("home.jsonl"), home.list().orEmpty().toList())
        assertEquals(emptyMap(), said(emptyList()).written(), "the next count goes through the link")
    }

    private companion object {
        const val FIVE = GroupCounts.SMALLEST
    }
}

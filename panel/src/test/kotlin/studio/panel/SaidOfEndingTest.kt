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
        listOf("Asha Rao", "मीनू", "Jo").fold(PanelBook()) { book, name ->
            val invited =
                book.invite(name, "Pixel 6a", PanelLanguage.ENGLISH, PanelDay(FIVE)) {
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
    fun theOrderDoesNotTellWhoWroteWhat() {
        val files = listOf("so", "far", "home").map { file(words(it)) }
        val written = said(files).written()
        assertEquals(written, said(files.reversed()).written())
        assertEquals(listOf("far", "home", "so"), written.getValue("home.jsonl").texts())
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
    }

    @Test
    fun onlyTickedWordsAboutTheEndingOfAKnownRoadAreFiled() {
        val mark = SeasonPeople.mark()
        val files =
            listOf(
                file(words("no", ticked = false), words("early", SeasonPeople.EPISODES.dec()), words("filed")),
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
        // A second working copy has a file of this name and no folder.
        copy.resolve(".git").writeText("gitdir: elsewhere")
        val ways =
            listOf(copy, copy.resolve("a/b"), outside.resolve("../copy/notes"), link, link.resolve("a"), File("."))
        for (way in ways) assertFailsWith<IllegalArgumentException>("$way") { said.file(way, book) }
        assertEquals(emptyList(), inside.list().orEmpty().toList())
        assertEquals(setOf(".git", "notes"), copy.list().orEmpty().toSet())
        said.file(outside, book)
    }

    private companion object {
        const val FIVE = GroupCounts.SMALLEST
    }
}

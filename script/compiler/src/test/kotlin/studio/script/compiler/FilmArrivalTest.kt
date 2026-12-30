package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_CLIP_INVALID
import studio.kernel.ProblemCode.BIND_WALL_INVALID
import studio.script.compiler.FilmText.STORY
import studio.script.compiler.report.mediaShown
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.FilmTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The engine opens nothing that has not come. The question would be a bare list, and nobody would know why. */
@Suppress("MagicNumber") // Questions about the wall.
internal class FilmArrivalTest {
    private val film = "17:14 Brae: [video, 0.01] The yard.\n"
    private val start = STORY.substringBefore(film)
    private val question = STORY.substringAfter(film).substringBefore("17:16")
    private val end = STORY.substringAfter(question)

    @Test
    fun aFilmComesBeforeItsQuestion() {
        assertEquals(emptyList(), told(start + film + question + end))
        assertEquals(listOf(late("yard", "send it")), told(start + question + film + end))
        assertEquals(listOf(luck("yard", "send it")), told(start + ASKED + branch(film) + question + end))
        assertEquals(emptyList(), told(start + ASKED + branch(film + question) + end))
        assertEquals(emptyList(), told(start + ASKED + branch(film) + branch(question) + end), "the same way twice")
        val other = "% IF -WANTED | He does not\n17:15 Brae: [video, 0.01] The yard, all the same.\n% END\n"
        val both = FilmText.bind() + ART.replace("17:14", "17:15")
        assertEquals(emptyList(), told(start + ASKED + branch(film) + other + question + end, both), "one on each way")
        val early = FilmTitle(start + question + film + end, FilmText.bind()).faults().single()
        assertEquals(BIND_CLIP_INVALID, early.code)
        val line = FilmText.bind().lines()[assertNotNull(early.ref).line - 1]
        assertEquals("[[choice]]", line)
    }

    @Test
    fun ofTwoTakesBothHaveToCome() {
        val two = FilmText.bind().replace("\"film(yard)\"", "\"film(yard,gate)\"")
        assertEquals(listOf(late("gate", "send it")), told(STORY, two))
        val gate = "17:16 Brae: [video, 0.01] The gate.\n"
        assertEquals(emptyList(), told(STORY.replace(gate, "").replace(film, film + gate), two))
    }

    @Test
    fun aWallComesWithItsLineOrFromAnEarlierEvening() {
        val at = "at = 'message(brae, \"Everything that was filmed\")'\n"
        val story = WallText.STORY + "17:25 Brae: The firm writes.\n"

        fun faults(line: String): List<Problem> = FilmTitle(story, WallText.bind()).change(at, line).faults()

        val told = faults("at = 'message(brae, \"The firm writes\")'\n")
        assertEquals(
            List(3) { BIND_WALL_INVALID to late("depot-wall", "hand it over") },
            told.map { it.code to it.message },
        )
        assertEquals(emptyList(), faults(""))
        val line = "17:20 Brae: Everything that was filmed.\n"
        val some = story.replace(line, ASKED + branch(line))
        assertEquals(List(3) { luck("depot-wall", "hand it over") }, told(some, WallText.bind()))
    }

    /** What was sent yesterday still stands in the chat, and a wall brings its films. */
    @Test
    fun aFilmMayHaveComeEarlierOrWithAWall() {
        val rows = FilmText.bind().replace(ART, "")
        assertEquals(emptyList(), season(start + film, ART, rows))
        assertEquals(listOf(luck("yard", "send it")), season(start + ASKED + branch(film), ART, rows))
        assertEquals(listOf(late("yard", "send it")), season(start, "", rows))
        val bag = "at = \"Show me the bag\"\npresent = \"tool\"\ntool = \"film\"\nartifact = "
        val asked = WallText.bind().replace("$bag\"wall(depot-wall)\"", "$bag\"film(yard-walk)\"")
        assertEquals(2, asked.split("film(yard-walk)").size)
        assertEquals(emptyList(), told(WallText.STORY, asked))
    }

    /** A log that somebody types may be a film as well. Its row names the line, and tomorrow the film has come. */
    @Test
    fun aTypedLineBringsAFilm() {
        val typed = "17:14 Brae: 17.14 Somebody in the yard.\n"
        val rows = FilmText.bind().replace(ART, "")
        val brought = rows.replace("id = \"yard\"\n", "id = \"yard\"\nat = 'message(brae, \"17.14 Somebody\")'\n")
        assertEquals(listOf(late("yard", "send it")), told(start + typed + question + end, rows))
        assertEquals(listOf(late("yard", "send it")), told(start + question + typed + end, brought))
        assertEquals(listOf(luck("yard", "send it")), told(start + ASKED + branch(typed) + question + end, brought))
        val pack = FilmTitle(start + typed + question + end, brought).pack()
        val line = pack.ops.indexOfFirst { ((it as? Op.Say)?.body as? Body.Text)?.text.orEmpty().startsWith("17.14") }
        assertEquals(line, assertNotNull(FilmTable.TABLE.of(pack)?.get(AssetId("yard"))).item)
        assertEquals(setOf(line), pack.mediaShown()["film yard"])
        val evenings = evenings(start + typed + end, brought.substringBefore("[[choice]]"), rows).packs()
        assertEquals(listOf(line, -1), evenings.map { FilmTable.TABLE.of(it)?.get(AssetId("yard"))?.item })
    }

    /** The first evening is [story], the question stands in the second one. */
    private fun season(
        story: String,
        art: String,
        rows: String,
    ): List<String> = evenings(story, art, rows).faults().map { it.message }

    private fun evenings(
        story: String,
        art: String,
        rows: String,
    ): FilmTitle {
        val next = "}, {id=\"e2\", number=2, file=\"e2.story\", name=\"The Next Day\"}]"
        val head = "= EP 2 | The Next Day | 08 Oct 2031 | Somebody was here.\n"
        val asked = head + start + question + end + "! 17:30 · Radio · The depot is closed.\n"
        return FilmTitle(story, art)
            .put("title.toml", FilmTitle.TITLE.replace("}]", next).encodeToByteArray())
            .put("seasons/s1/e2.story", asked.encodeToByteArray())
            .put("seasons/s1/e2.bind.toml", rows.encodeToByteArray())
    }

    private fun told(
        story: String,
        bind: String = FilmText.bind(),
    ): List<String> = FilmTitle(story, bind).faults().map { it.message }

    private fun late(
        id: String,
        send: String,
    ) = "BIND_ASKED_TOO_SOON: '$id' has not come when this is asked, so $send further up or move the question below it"

    private fun luck(
        id: String,
        send: String,
    ) = "BIND_ASKED_TOO_SOON: '$id' has not come in the world -WANTED when this is asked, so $send above the branch " +
        "or move the question into it"

    private fun branch(lines: String) = "% IF WANTED | He wants to see it\n$lines% END\n"

    private companion object {
        const val ART = "[[art]]\nat = 'message(brae, 17:14, \"[video\")'\nassets = [\"yard\"]\n"
        const val ASKED =
            "? Do you want to see it?\n- [ok] Show me => Brae: \"Good.\" {WANTED}\n" +
                "- [ok] Leave it => Brae: \"As you like.\"\n"
    }
}

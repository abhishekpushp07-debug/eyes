package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.bind.LookRows
import studio.script.compiler.bind.Said
import studio.script.compiler.bind.ask
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MediaGate
import studio.script.compiler.report.MediaReport
import studio.script.compiler.report.MediaWeights
import studio.script.compiler.report.films
import studio.script.compiler.report.secondLook
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val MOST = 3_000_000L
private const val A_BLINK = 12

/** What the writer's tools say about the fixture before and after its second look. */
internal class CartTitleTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private fun source(after: Boolean): TitleSource = CartTitle.lay(temporary.newFolder().toPath(), after)

    private fun PreparedTitle.packs(): List<EpisodePack> =
        files.filterKeys { it != "title.pack" }.values.map { checkNotNull(PackCodec.V1.decode(it).getOrNull()) }

    private fun report(source: TitleSource): MediaReport = checkNotNull(MediaReport.of(source).getOrNull())

    @Test
    fun theLogAndThePhotoAreProposedUntilTheWriterSaidYes() {
        val before = source(after = false)
        val packs = CartTitle.build(before).packs()
        val proposed = packs.flatMap { pack -> pack.secondLook().map { it.item to it.why.name } }
        assertEquals(listOf("s1.e1.q1" to "TYPED_LOG", "s1.e1.q2" to "TOUCHED_STILL"), proposed)
        val asked = proposed.joinToString("\n") { (item, _) -> packs.first().ask(item).toToml() }
        assertEquals(asked, report(before).questions)
        assertEquals("", report(source(after = true)).questions)
    }

    @Test
    fun theWritersYesStandsInTheRowsOfTheTool() {
        val books =
            CartTitle
                .build(source(after = true))
                .seasons
                .single()
                .books
        val words = checkNotNull(books.of(LookRows.TABLE)).value.look
        val pack = CartTitle.build(source(after = false)).packs().first()
        assertEquals(listOf("s1.e1.q1", "s1.e1.q2"), words.map { it.item })
        for (word in words) {
            assertEquals(Said.YES, word.said)
            assertEquals(pack.ask(word.item), word.copy(answer = "", why = ""))
        }
    }

    /** The words of the film carry the times of the log, and whoever only reads them must come to the same answer. */
    @Test
    fun theFilmShowsWhatTheAnswersName() {
        val packs = CartTitle.build(source(after = true)).packs()
        val film =
            packs
                .first()
                .films()
                .films
                .single()
        for (option in packs
            .first()
            .interactions
            .first()
            .options) {
            val moment = assertIs<Moment>(option.targets.first())
            val time = assertIs<Target.Message>(option.targets.last()).fragment.substringBefore(' ').replace('.', ':')
            val told = film.words.seen.single { it.text.startsWith(time) }
            // Nearly all of what the words tell. A film stands on its first and last frame by itself, so those count for nobody.
            assertTrue(moment.frame - moment.within in told.from..told.from + A_BLINK, time)
            assertTrue(moment.frame + moment.within in told.to - A_BLINK..told.to, time)
        }
        val touched =
            packs
                .last()
                .interactions
                .flatMap { it.options }
                .flatMap { it.targets }
                .filterIsInstance<RegionAt>()
        assertEquals(film.things.map { it.id }.toSet(), touched.map { it.region }.toSet())
        for (answer in touched) {
            val thing = film.things.single { it.id == answer.region }
            assertTrue(thing.at(answer.frame) != null && thing.at(answer.through) != null, thing.id)
        }
    }

    /** Who hears the film goes from line to line. Whichever line he means, he stands inside of one answer and no other. */
    @Test
    fun everyLineOfTheFilmLeadsToItsOwnAnswer() {
        val title = source(after = true)
        val pack = CartTitle.build(title).packs().first()
        val answers = pack.interactions.first().options.map { it.targets.filterIsInstance<Moment>().single() }
        val lines =
            pack
                .films()
                .films
                .single()
                .words.seen
        for (line in lines) assertEquals(1, answers.count { line.from in it.frame - it.within..it.frame + it.within }, line.text)
        assertEquals(emptyList(), report(title).faults)
    }

    @Test
    fun nothingIsMissingTooHeavyOrWithoutWords() {
        for (after in listOf(false, true)) {
            val built = CartTitle.build(source(after))
            val packs = built.packs()
            assertEquals(emptyList(), MediaGate(MediaWeights(built.assets.files)).faults(packs))
            val films = packs.flatMap { it.films().films }
            assertEquals(packs.map { after }, packs.map { it.films().films.isNotEmpty() })
            assertEquals(emptyList(), films.flatMap { it.faults() })
            val size = built.assets.files.sumOf { it.size }
            assertTrue(size < MOST, "$size bytes")
        }
    }
}

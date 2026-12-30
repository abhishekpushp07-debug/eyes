package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.PlaceRules
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.mixedQuestions
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.lower.StoryData
import studio.script.compiler.lower.Written
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.script.model.scene.TapePoint
import studio.script.model.story.PlaceRow
import studio.script.model.story.PlaceRows
import studio.script.model.story.places
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Lines of the script.
internal class PlaceRulesTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val room =
        with(MediaSample.room()) {
            val tape = listOf("near", "middle", "far").map { TapePoint(it, it, things.spots.first().at) }
            PlaceRef(id, label, floors, stands, RoomThings(things.spots, tape))
        }
    private val things = room.things.spots.map { spot(it.id) }
    private val stand = spot(room.stands.first().id)
    private val storeRoom = Fixtures.repoRoot().resolve("titles/_fixtures/p68")
    private val ends = room.things.tape.map { spot(it.id) }

    private fun spot(name: String) = Target.Hotspot(room.id, name)

    private fun said(vararg answers: Target): String? {
        val options = answers.map { OptionDef("This", targets = listOf(it)) }
        val question = InteractionDef(Presentation.TOOL, "place", Resolution.RETRY, "Which?", null, options)
        val ops = listOf(Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(MediaSample.header(), ops, listOf(question))
        val lowered = LoweredEpisode(pack, OpSourceMap(listOf(SourceRef("e3.story", 7), SourceRef("e3.story", 9))))
        val problem = lowered.mixedQuestions(listOf(room)).singleOrNull()
        assertEquals(problem?.let { 7 }, problem?.ref?.line)
        return problem?.message
    }

    @Test
    fun oneQuestionAsksForOneThing() {
        val length = SetOf(ends.take(2).toSet())
        for (fair in listOf(things, listOf(stand), listOf(length))) assertNull(said(*fair.toTypedArray()))
        assertEquals("Ask for one of these: a touch, a length", said(things.first(), length))
        assertNull(said(Target.Hotspot(AssetId("photo"), "face")), "a picture is not our question")
    }

    @Test
    fun aNameThatIsNoneOfTheThreeIsNamed() {
        val wrong =
            listOf(
                ends.first(),
                spot("cellar"),
                SetOf(setOf(ends.first())),
                SetOf(ends.take(2).toSet(), 1),
                SetOf(ends.toSet()),
                Target.Sequence(ends.take(2)),
                Target.Sequence(things),
            )
        val sentence = "Name a thing or a stand of a bound place, or two different points of its tape"
        for (target in wrong) assertEquals(sentence, said(things.first(), target), "$target")
    }

    /** Two episodes with the room in the first one. [given] is the episode that hands out its pin. */
    private fun season(given: Int): SeasonInput {
        val source = checkNotNull(ManifestReader.read(storeRoom).getOrNull())
        val pin = PinId("P05")
        val rows = PlaceRows(listOf(PlaceRow(room.id, pin, "The room", emptyList())))
        val written =
            Written(rows, "e01.bind.toml", checkNotNull(TomlSource.read(storeRoom.resolve("title.toml")).getOrNull()))
        val episodes =
            (1..2).map { number ->
                val pins = listOf(PinDef(pin, "P05", "A key")).filter { number == given }
                val header = MediaSample.header().copy(episode = number)
                val pack = EpisodePack(header, listOf(Op.Lock("End", true)), emptyList(), pins = pins)
                val tables = if (number == 1) StoryData(mapOf(PlaceRows.TABLE to written)) else StoryData()
                LoweredEpisode(pack, OpSourceMap(listOf(SourceRef("e$number.story", 1))), tables)
            }
        return SeasonInput(source, bindSeason(source, source.manifest.seasons.single(), false), episodes)
    }

    @Test
    fun aRoomNeedsAPinThatSomebodyCanHaveByThen() {
        fun late(given: Int) = PlaceRules.check(season(given)).count { "No pin 'P05' up to this episode" in it.message }
        assertEquals(listOf(0, 1), listOf(late(given = 1), late(given = 2)))
    }

    /** The rooms that stand open in each episode, when these blocks were written for them. */
    private fun rooms(
        title: Path,
        blocks: (PlaceRows) -> List<PlaceRows?>,
    ): List<Set<String>> {
        val source = checkNotNull(ManifestReader.read(title).getOrNull())
        val whole = source.manifest.seasons.single()
        val first = checkSeason(source, whole).episodes.single()
        val toml = checkNotNull(TomlSource.read(title.resolve("title.toml")).getOrNull())
        val episodes =
            blocks(checkNotNull(first.tables.of(PlaceRows.TABLE)).value).mapIndexed { index, rows ->
                val header = first.pack.header.copy(episode = index + 1)
                val pack = EpisodePack(header, listOf(Op.Lock("End", true)), pins = first.pack.pins)
                val tables = rows?.let { StoryData(mapOf(PlaceRows.TABLE to Written(it, "e.bind.toml", toml))) }
                LoweredEpisode(pack, OpSourceMap(listOf(SourceRef("e.story", 1))), tables ?: StoryData())
            }
        val input = SeasonInput(source, bindSeason(source, whole, false), episodes)
        val made = MadeTables(input).also { PlaceRules.make(input, it) }
        return episodes.map { it.pack }.map { pack ->
            val tables = made.of(pack.header.episode) ?: StoryData()
            val places = pack.withTables(tables.packed, tables.pictures).places()
            places.values.mapTo(mutableSetOf()) { it.label }
        }
    }

    private fun PlaceRows.each(change: (PlaceRow) -> PlaceRow): PlaceRows = copy(place = place.map(change))

    @Test
    fun aRoomStaysOpenInEveryLaterEpisode() {
        val before = setOf("The store room")
        val after = setOf("After the fire")
        val rooms =
            rooms(storeRoom) { first ->
                listOf(null, first, null, first.each { it.copy(label = after.single()) }, null)
            }
        assertEquals(listOf(emptySet(), before, before, after, after), rooms)
    }

    @Test
    fun anotherRoomDoesNotCloseTheFirst() {
        val title = temporary.newFolder().toPath()
        storeRoom.toFile().copyRecursively(title.toFile(), overwrite = true)
        val places = title.resolve("assets/place")
        val drawing = Files.readString(places.resolve("storeroom.json"))
        Files.writeString(places.resolve("cellar.json"), drawing.replaceFirst("storeroom", "cellar"))
        val rooms =
            rooms(title) { first ->
                listOf(first, first.each { it.copy(id = AssetId("cellar"), label = "The cellar") }, null)
            }
        val both = setOf("The store room", "The cellar")
        assertEquals(listOf(setOf("The store room"), both, both), rooms)
    }
}

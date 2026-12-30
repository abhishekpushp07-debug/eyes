package studio.engine.files

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.FirstRight
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.DirectorSnapshot
import studio.engine.ending.Seasons
import studio.engine.forTitle
import studio.engine.query.filePage
import studio.engine.query.revealedPages
import studio.engine.randomPlay
import studio.engine.referenceId
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.compact
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.recordIn
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whoever opens a paper of an earlier evening finds its lines there. A name in the list with nothing behind it would be a lie. */
@Suppress("MagicNumber") // The first evening, and the half of one.
internal class HeldPagesTest {
    @Test
    fun aPaperOfAnEarlierEveningIsTheOneHeHeldAndNoEarlierPackHasIt() {
        for (id in listOf("p58", "p61", "p70", referenceId)) {
            val season = Seasons(id)
            val papers = season.title.papers()
            assertTrue(papers.any { (_, home) -> home.episode < season.episodes.last }, id)
            for (reader in season.episodes) {
                for ((paper, home) in papers) season.assertGoesOn(paper, home.episode, reader)
            }
        }
    }

    private fun Seasons.assertGoesOn(
        paper: FileDef,
        home: Int,
        reader: Int,
    ) {
        val name = "${title.manifest.id.value}, ${paper.id.value} on evening $reader"
        val page = pack(reader).filePage(paper)
        val then = pack(home).filePage(paper)
        assertTrue(then.passages.isNotEmpty(), name)
        if (reader < home) {
            assertEquals(emptyList(), page.passages, name)
        } else {
            assertEquals(then.template to then.passages.toList(), page.template to page.passages.toList(), name)
        }
    }

    /** The pages are picture and not place. So the save of that build, and one from before the pins were split, stand where they stood. */
    @Test
    fun anEveningSavedBeforeThePagesWentOnGoesOnAtItsPlace() {
        var former = 0
        for (id in listOf("p58", "p70", referenceId)) {
            val season = Seasons(id)
            for (evening in season.episodes.drop(1)) {
                val (file, world) = season.halfway(evening)
                val now = season.pack(evening)
                val saved = checkNotNull(file.current)
                val before = listOfNotNull(saved.structureHash, now.formerStructure)
                former += before.size - 1
                for (structure in before) {
                    reopened(
                        file.copy(current = saved.copy(structureHash = structure)),
                        now,
                        world,
                        "$id, evening $evening",
                    )
                }
            }
        }
        assertTrue(former > 0, "At least one save from before the pins were split")
    }

    private fun reopened(
        file: SaveFile,
        now: EpisodePack,
        world: World,
        name: String,
    ) {
        val saved = checkNotNull(file.current)
        assertNotEquals(now.header.contentHash, saved.contentHash, name)
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(file).getOrNull())
        SaveRig(store, file.titleId, SamplePacks(::sample)).use { rig ->
            val session = rig.open()
            val frame = session.state.value
            assertNull(frame.notice, name)
            assertTrue(saved.journal.inputs.isNotEmpty(), name)
            assertEquals(saved.journal, session.journal, name)
            assertEquals(saved.director.revealed, frame.director.revealed, name)
            assertEquals(WorldHash.of(world), WorldHash.of(session.world), name)
            val pack = checkNotNull(frame.view.pack)
            assertEquals(now.header.contentHash, pack.header.contentHash, name)
            rig.close(session)
        }
    }

    /** In the middle of the second evening an update mends a word on last evening's note. He reads the page as it stands now. */
    @Test
    fun aPaperCorrectedByAnUpdateReadsAsItStandsNow() {
        val season = Seasons("p70")
        val (file, world) = season.halfway(2)
        val note =
            season.title
                .papers()
                .single { (paper) -> paper.id.value == "repair" }
                .first
        val pack = season.pack(2).corrected(note)
        assertEquals(checkNotNull(file.current).structureHash, pack.header.structureHash)
        val pins = persistentListOf(Target.Line(note.id, 1))
        val view = file.view.copy(player = file.view.player.copy(linePins = pins))
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(file.copy(view = view)).getOrNull())
        val packs = SamplePacks { id, number -> if (number == 2) season.title to pack else sample(id, number) }
        SaveRig(store, file.titleId, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advance(0)
            val frame = session.state.value
            assertNull(frame.notice)
            assertEquals(WorldHash.of(world), WorldHash.of(session.world))
            val page = session.revealedPages(frame).single { it.file.id == note.id }
            assertEquals(listOf(MENDED), page.passages.map { it.second })
            assertEquals(listOf(MENDED), session.savedLines(frame).map { it.excerpt }, "his own note of it too")
            rig.close(session)
        }
    }

    private fun EpisodePack.corrected(paper: FileDef): EpisodePack {
        val name = paper.recordIn(header)
        val page = JsonObject(direction.getValue(name) + ("pages" to JsonArray(listOf(JsonPrimitive(MENDED)))))
        val mended = direction + (name to page)
        return EpisodePack(
            header,
            ops,
            interactions,
            pages,
            pins,
            places,
            assets,
            mended,
            infoPages,
            tables,
        ).withHashes()
    }

    /** Half of a later evening, played and saved on the pack as it was. */
    private fun Seasons.halfway(evening: Int): Pair<SaveFile, World> {
        var file = SaveFile(title.manifest.id, title.manifest.version)
        for (number in 1 until evening) {
            val start = World.start(title, pack(number), file.season.carryFor(number), SEED)
            file = file.finish(number, SEED, randomPlay(pack(number), start, SEED))
        }
        val before = pack(evening).before(title)
        val carry = file.season.carryFor(evening)
        val start = World.start(title, before, carry, SEED)
        val inputs = randomPlay(before, start, SEED)
        val journal = Journal(inputs.take(inputs.size.inc() / 2).toPersistentList())
        val step = assertIs<ReplayResult.Finished>(Replayer.replay(before, start, journal)).step
        val place = DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size, locked = false)
        val header = before.header
        val current =
            CurrentEpisode(step.world.episode, header.contentHash, header.structureHash, carry, SEED, journal, place)
        return file.copy(current = current) to step.world
    }

    /** No pack knew the papers of an earlier one. */
    private fun EpisodePack.before(title: TitlePack): EpisodePack {
        val kept =
            title
                .papers()
                .filter { (_, home) ->
                    home.episode < header.episode
                }.map { it.first.recordIn(header) }
        assertTrue(kept.isNotEmpty() && direction.keys.containsAll(kept), "$kept")
        val own = direction - kept.toSet()
        return EpisodePack(header, ops, interactions, pages, pins, places, assets, own, infoPages, tables).withHashes()
    }

    private fun TitlePack.papers(): List<Pair<FileDef, FileOrigin>> =
        checkNotNull(files).files.mapNotNull { file ->
            when (val source = file.source) {
                is FileContent.Document -> file to source.origin
                is FileContent.Log -> file to source.origin
                else -> null
            }
        }

    private fun FileDef.recordIn(reader: PackHeader): String =
        when (val paper = source) {
            is FileContent.Document -> paper.recordIn(reader)
            is FileContent.Log -> paper.recordIn(reader)
            else -> error("No paper")
        }

    /** Found on `p61`: Harm sent the label of the bag on the second evening, and on the third it was gone. */
    @Test
    fun theLabelOfTheBagIsThereOnTheThirdEvening() {
        val (title, last) = seasonUntil("p61", 2)
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(last).getOrNull())
        SaveRig(store, title.manifest.id, SamplePacks(::sample)).use { rig ->
            val session = rig.open()
            session.intent(Intent.StartEpisode(3))
            session.intent(Intent.Unlock())
            rig.time.advance(0)
            assertEquals(listOf("bag-31"), session.revealedFiles(session.state.value)?.files?.map { it.id.value })
        }
    }

    /** The save after [evenings] played to their end, always with the first option that is right. */
    private fun seasonUntil(
        id: String,
        evenings: Int,
    ): Pair<TitlePack, SaveFile> {
        var journal = Journal()
        val driver = EngineDriver.forTitle(id) { _, input -> if (input != null) journal = journal.append(input) }
        val title = sample(id).first
        var file = SaveFile(title.manifest.id, title.manifest.version)
        for (number in 1..evenings) {
            journal = Journal()
            driver.start(number)
            val world = driver.runPolicy(FirstRight).world
            val pack = driver.fixture.second
            val current =
                CurrentEpisode(
                    world.episode,
                    pack.header.contentHash,
                    pack.header.structureHash,
                    carry =
                        file.season.results
                            .lastOrNull()
                            ?.carry ?: Carry(),
                    journal = journal,
                    director = DirectorSnapshot(revealed = world.seq, ended = true),
                )
            file = file.copy(current = current).compact(title, pack, world)
        }
        return title to file
    }

    private companion object {
        const val SEED = 7L
        const val MENDED = "Runs fast, nine to twelve minutes."
    }
}

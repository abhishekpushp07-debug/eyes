package studio.engine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.CachedPacks
import studio.engine.session.History
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.Restored
import studio.engine.session.SessionNotice
import studio.engine.session.cached
import studio.engine.session.restore
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.script.model.Cast
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.testkit.TestDispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The writer has corrected the episode while somebody is in the middle of it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EarlierEditionTest {
    private val title = sample().first
    private val old = sample().second
    private val said = old.ops.filterIsInstance<Op.Say>().first { it.body is Body.Text }
    private val more = said.copy(body = Body.Text("One line more"))
    private val corrected = edition(old.ops + more)
    private val reworded = edition(old.ops.map { if (it == said) more else it })
    private val turned = turned()
    private val start = World.start(title, old)
    private val evening = evening()

    private class Place(
        val current: CurrentEpisode,
        val step: Step,
        val next: Input,
    )

    private fun edition(ops: List<Op>): EpisodePack =
        with(old) { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction).withHashes() }

    /** The answers stand in another order, so what he chose no longer plays in it. */
    private fun turned(): EpisodePack {
        val swapped =
            old.interactions.map {
                val options = it.options.reversed()
                InteractionDef(it.present, it.tool, it.resolve, it.prompt, it.anchor, options, it.closesAt)
            }
        return with(old) { EpisodePack(header, ops, swapped, pages, pins, places, assets, direction).withHashes() }
    }

    /** Every place at which he can put the phone down, with what he does next. */
    private fun evening(): List<Place> =
        buildList {
            var journal = Journal()
            var step = Vm.run(old, start)
            while (step.world.status == Status.RUNNING) {
                val input = assertNotNull(firstRightInput(old, step))
                add(Place(saved(journal, step), step, input))
                val next = assertNotNull(Vm.apply(old, step.world, input).getOrNull())
                journal = journal.append(input, step.world, next)
                step = next
            }
        }

    private fun saved(
        journal: Journal,
        step: Step,
    ) = CurrentEpisode(
        start.episode,
        old.header.contentHash,
        old.header.structureHash,
        journal = journal,
        director = DirectorSnapshot(step.world.seq, completedEmits = step.emits.size),
    )

    private inner class Build(
        val installed: EpisodePack = corrected,
        val kept: EpisodePack? = old,
        packs: PackSource = SamplePacks(),
    ) : PackSource by packs {
        var asked = NONE

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
            Outcome.Ok(if (key == start.episode) installed else sample(key.title.value, key.episode).second)

        override suspend fun earlier(
            key: EpisodeKey,
            structure: String,
        ): EpisodePack? {
            asked++
            return kept
        }
    }

    private suspend fun PackSource.open(current: CurrentEpisode): Restored {
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        return assertNotNull(restore(title, file, SEED).getOrNull())
    }

    @Test
    fun fromEveryPlaceHeFinishesTheEveningHeBegan() =
        runTest {
            assertTrue(evening.size >= PLACES, "${evening.size} places")
            assertNotEquals(old.header.structureHash, corrected.header.structureHash)
            val end = evening.last().let { assertNotNull(Vm.apply(old, it.step.world, it.next).getOrNull()) }
            for ((index, place) in evening.withIndex()) {
                val restored = Build().open(place.current)
                assertSame(old, restored.pack)
                assertNull(restored.notice)
                assertEquals(place.step.world, restored.step.world)
                assertEquals(place.current.journal, restored.file?.current?.journal)
                val finished =
                    evening.drop(index).fold(restored.step) { step, at ->
                        assertNotNull(Vm.apply(restored.pack, step.world, at.next).getOrNull())
                    }
                assertEquals(end.world, finished.world)
            }
        }

    @Test
    fun whileHePlaysEverybodySeesHisEditionAndTheNextDayIsTheNewOne() =
        runTest {
            val build = Build()
            val tasks = TestDispatchers(testScheduler)
            val session = build.cached(backgroundScope, tasks.dispatchers, emptyMap(), {}) { _, _ -> error("No index") }
            assertSame(corrected, session.episode(start.episode).getOrNull())
            session.open(evening.last().current)
            assertSame(old, session.episode(start.episode).getOrNull())
            val tomorrow = start.episode.copy(episode = start.episode.episode.inc())
            assertEquals(build.episode(tomorrow).getOrNull(), session.episode(tomorrow).getOrNull())
        }

    @Test
    fun anEditionThatDoesNotFitIsAsGoodAsNone() =
        runTest {
            val place = evening.last().current
            val impossible = place.copy(journal = Journal().append(Input.Choose(Int.MAX_VALUE, Int.MAX_VALUE)))
            val broken =
                listOf(Build(kept = null), Build(kept = corrected), Build(kept = sample(episode = OTHER).second))
            val restarts = broken.map { it.open(place) } + Build().open(impossible)
            for (restored in restarts) {
                assertSame(corrected, restored.pack)
                assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, restored.notice)
            }
        }

    @Test
    fun aBuildThatFitsIsNeverAskedForAnotherEdition() =
        runTest {
            val place = evening.last().current
            for (pack in listOf(old, reworded)) {
                val build = Build(installed = pack)
                assertSame(pack, build.open(place).pack)
                assertEquals(NONE, build.asked)
            }
            val unknown = Build()
            assertSame(corrected, unknown.open(place.copy(contentHash = "", structureHash = "")).pack)
            assertEquals(NONE, unknown.asked)
        }

    /** The check of a build keeps such a title from being made. If one is made after all, he begins again and is let in. */
    @Test
    fun aTitleThatForgotWhatHisEditionNamesStillLetsHimIn() =
        runTest {
            val bare = with(title.manifest) { TitleManifest(id, name, version, engineApi, seasons = seasons) }
            val others = title.cast.contacts.filter { it.id != start.player }
            val poorer =
                others.map { title.copy(cast = Cast(title.cast.contacts - it, title.cast.threads)) } +
                    title.copy(places = emptyMap(), assets = emptyMap(), files = null) +
                    title.copy(lexicon = emptyMap(), manifest = bare)
            for (known in poorer) {
                for (place in evening) {
                    val file = SaveFile(title.manifest.id, title.manifest.version, current = place.current)
                    val restored = assertNotNull(Build().restore(known, file, SEED).getOrNull())
                    val notice = SessionNotice.EPISODE_RESTARTED_BY_UPDATE.takeIf { restored.pack !== old }
                    assertEquals(notice, restored.notice)
                }
            }
        }

    @Test
    fun whatHeHasJustFinishedInHisEditionCanBeLookedAt() =
        runTest {
            val tasks = TestDispatchers(testScheduler)
            val source =
                Build(installed = turned).cached(backgroundScope, tasks.dispatchers, emptyMap(), {}) { _, _ ->
                    error("No index")
                }
            source.open(evening.last().current)
            val season = finishedEpisode(title.manifest.id.value, SEED).after.season
            val tomorrow = start.episode.copy(episode = start.episode.episode.inc())
            val history = History(title) { (source as CachedPacks).history(it).getOrNull() }
            assertEquals(season.results.size, history.episodes(tomorrow, season).size)
        }

    @Test
    fun theNextEveningHeSeesTheDayAsHePlayedIt() =
        runTest {
            val season = finishedEpisode(title.manifest.id.value, SEED).after.season
            assertEquals(old.header.structureHash, season.results.single().edition)
            val tomorrow = start.episode.copy(episode = start.episode.episode.inc())

            suspend fun days(build: Build) =
                History(title, build::earlier) { build.episode(it).getOrNull() }
                    .episodes(tomorrow, season)
                    .map { it.revealed }

            val asPlayed = days(Build(installed = old))
            assertEquals(asPlayed, days(Build(installed = turned)))
            assertEquals(asPlayed, days(Build(installed = corrected)), "without the line that came later")
            assertEquals(emptyList(), days(Build(installed = turned, kept = null)))
            val fits = Build(installed = reworded)
            days(fits)
            assertEquals(NONE, fits.asked)
        }

    /** The title counts the lines of the script of today, and he played the script of before. */
    @Suppress("MagicNumber") // Everything but its end.
    @Test
    fun aFileThatOpenedOnThatDayStaysOpen() =
        runTest {
            val season = finishedEpisode(title.manifest.id.value, SEED).after.season
            val tomorrow = start.episode.copy(episode = start.episode.episode.inc())
            val longer = edition(old.ops.dropLast(1) + more + more + old.ops.last())
            val build = Build(installed = longer)
            val origin = FileOrigin(start.episode.season, start.episode.episode)
            val opens = FileVisibility.AtAnchor(origin, old.ops.size)
            val history = History(title, build::earlier) { build.episode(it).getOrNull() }
            assertEquals(setOf(opens), history.passed(tomorrow, season, setOf(opens)))
        }

    @Test
    fun theChatsOfThatDayAreThereInTheRunningStory() {
        val file = finishedEpisode(title.manifest.id.value, SEED).after

        fun yesterday(build: Build): Int =
            SaveRig(AtomicStore(MemoryFileSpace()).apply { save(file) }, source = build).use { rig ->
                val session = rig.open()
                session.intent(Intent.StartEpisode(start.episode.episode.inc()))
                rig.time.advance(A_WHILE_MS)
                var count = NONE
                rig.time.scope.launch {
                    count = title.cast.threads.sumOf { chat -> session.history(chat.id).count { it.history } }
                }
                rig.time.advance(A_WHILE_MS)
                rig.close(session)
                count
            }

        val asPlayed = yesterday(Build(installed = old))
        assertTrue(asPlayed > NONE)
        assertEquals(asPlayed, yesterday(Build(installed = turned)))
    }

    /** The app was ended while the end of the evening was on the screen, and he opens it once more. */
    @Test
    fun heFindsTheEndOfHisEveningAsHeLeftIt() =
        runTest {
            val file = finishedEpisode(title.manifest.id.value, SEED).after
            assertNull(file.current)

            suspend fun end(build: Build) = assertNotNull(build.restore(title, file, SEED).getOrNull()).step.world.seq

            val asPlayed = end(Build(installed = old))
            assertTrue(asPlayed > NONE)
            assertEquals(asPlayed, end(Build(installed = turned)))
        }

    private companion object {
        const val NONE = 0
        const val A_WHILE_MS = 1_000L
        const val PLACES = 6
        const val SEED = 0L
        const val OTHER = 2
    }
}

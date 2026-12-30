package studio.engine

import org.junit.Test
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Update
import studio.engine.session.rebuild
import studio.engine.session.update
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** He picked a clue up, and a new version of the story hands it to him. What he did then is not judged again. */
internal class PickedUpBeforeTest {
    private val fixture = sample()
    private val base = fixture.second
    private val pin = base.pins.first().id
    private val asks =
        List(ASKS) {
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("On")))
        }

    /** One question at each of the [places] and one more after them. */
    private fun pack(vararg places: GrantMode): EpisodePack {
        val story = places.flatMapIndexed { index, mode -> listOf(Op.Grant(pin, mode), Op.Ask(index)) }
        val ops = listOf(base.ops.first()) + story + Op.Ask(places.size) + Op.Lock("End", true)
        return EpisodePack(base.header, ops, asks.take(places.size.inc()), pins = base.pins).withHashes()
    }

    /** He walks past every place but the last. There he picks it up, answers, and answers the question after it. */
    private fun played(old: EpisodePack): Pair<World, List<Input>> {
        val start = World.start(fixture.first, old)
        val ways = asks.take(old.interactions.size).indices.map { Input.Choose(it, FIRST) }
        return start to ways.dropLast(REST) + Input.PinIt(pin) + ways.takeLast(REST)
    }

    private fun journal(inputs: List<Input>) = inputs.fold(Journal(), Journal::append)

    private val updates =
        listOf(
            pack(GrantMode.MANUAL) to pack(GrantMode.AUTO),
            pack(GrantMode.MANUAL, GrantMode.MANUAL) to pack(GrantMode.MANUAL, GrantMode.AUTO),
        )

    @Test
    fun aRunningEveningGoesOnWhenTheStoryNowHandsItOver() {
        for ((old, new) in updates) {
            val (start, inputs) = played(old)
            val journal = journal(inputs.dropLast(LAST))
            val before = assertIs<ReplayResult.Finished>(Replayer.replay(old, start, journal)).step
            val current =
                CurrentEpisode(
                    start.episode,
                    old.header.contentHash,
                    old.header.structureHash,
                    journal = journal,
                    director = DirectorSnapshot(before.world.seq, completedEmits = before.emits.size),
                )
            assertEquals(Update.TEXT, current.update(new))
            val manifest = fixture.first.manifest
            val file = SaveFile(manifest.id, manifest.version, current = current)
            val after = assertNotNull(rebuild(fixture.first, new, file, SEED).getOrNull())
            assertNull(after.notice)
            assertEquals(before.block, after.step.block)
            assertEquals(before.world.inventory.pins.keys, after.step.world.inventory.pins.keys)
        }
    }

    @Test
    fun aFinishedChapterKeepsItsChats() {
        for ((old, new) in updates) {
            val (start, inputs) = played(old)
            assertNotNull(Replayer.history(old, start, journal(inputs)))
            assertNotNull(Replayer.history(new, start, journal(inputs)))
        }
    }

    private companion object {
        const val ASKS = 3
        const val REST = 2
        const val FIRST = 0
        const val LAST = 1
        const val SEED = 0L
    }
}

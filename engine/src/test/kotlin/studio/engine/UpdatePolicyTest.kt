package studio.engine

import kotlinx.collections.immutable.persistentSetOf
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionNotice
import studio.engine.session.Update
import studio.engine.session.rebuild
import studio.engine.session.update
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class UpdatePolicyTest {
    private val title = sample().first
    private val mini = sample().second
    private val original = mini.ops.filterIsInstance<Op.Say>().first { it.body is Body.Text }
    private val edited = original.copy(body = Body.Text("Reworded"))
    private val text = pack(mini.ops.map { if (it == original) edited else it })
    private val inserted = pack(mini.ops + edited)
    private val breaking = pack(mini.ops, mini.interactions.map(::renameCarry))
    private val carry = Carry(flags = persistentSetOf(FlagId("BEFORE")))
    private val start = World.start(title, mini, carry)
    private val opening = Vm.run(mini, start)
    private val input = assertNotNull(FirstRight(title to mini, opening))
    private val step = assertNotNull(Vm.apply(mini, opening.world, input).getOrNull())
    private val saved =
        CurrentEpisode(
            start.episode,
            mini.header.contentHash,
            mini.header.structureHash,
            carry,
            journal = Journal().append(input, opening.world, step),
            director = DirectorSnapshot(step.world.seq, completedEmits = step.emits.size),
        )
    private val file = SaveFile(title.manifest.id, title.manifest.version, current = saved)

    @Test
    fun theFourMiniDiffCasesKeepTheWorldOrRestartOnlyTheCurrentEpisode() {
        assertEquals(Update.SAME, saved.update(mini))
        assertEquals(Update.TEXT, saved.update(text))
        assertEquals(Update.RESTART, saved.update(inserted))
        assertEquals(Update.RESTART, saved.update(breaking))
        val same = assertNotNull(rebuild(title, mini, file, SEED).getOrNull())
        assertEquals(step.world, same.step.world)
        val words = assertNotNull(rebuild(title, text, file, SEED).getOrNull())
        assertEquals(step.world.seq, words.step.world.seq)
        assertEquals(saved.director.revealed, words.point?.revealed)
        assertNull(words.notice)
        val items =
            words.step.world.threads.values
                .flatMap { it.items }
        assertTrue(items.filterIsInstance<Item.Bubble>().any { it.body == edited.body })
        for (revision in listOf(inserted, breaking)) {
            val restarted = assertNotNull(rebuild(title, revision, file, SEED).getOrNull())
            assertEquals(carry, restarted.carry)
            assertTrue(
                restarted.step.world.flags
                    .containsAll(carry.flags),
            )
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, restarted.notice)
            assertTrue(assertNotNull(restarted.file?.current).journal.inputs.isEmpty())
        }
    }

    @Test
    fun aRejectedReplayRestartsAndPublishesOneNotice() {
        val broken = saved.copy(journal = Journal().append(Input.Choose(INVALID, INVALID)))
        val slot = AtomicStore(MemoryFileSpace())
        assertIs<Outcome.Ok<Unit>>(slot.save(file.copy(current = broken)))
        SaveRig(slot).use { rig ->
            val session = rig.open()
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, session.state.value.notice)
            session.intent(Intent.AcknowledgeNotice)
            rig.time.advance(SEED)
            assertNull(session.state.value.notice)
            rig.close(session)
            val reopened = rig.open()
            assertNull(reopened.state.value.notice)
            rig.close(reopened)
        }
    }

    private fun pack(
        ops: List<Op>,
        interactions: List<InteractionDef> = mini.interactions,
    ): EpisodePack =
        with(mini) {
            EpisodePack(header, ops, interactions, pages, pins, places, assets, direction).withHashes()
        }

    private fun renameCarry(interaction: InteractionDef): InteractionDef =
        InteractionDef(
            interaction.present,
            interaction.tool,
            interaction.resolve,
            interaction.prompt,
            interaction.anchor,
            interaction.options.map { option ->
                OptionDef(
                    option.label,
                    option.say,
                    option.result,
                    option.pins,
                    option.targets,
                    option.flags.map { if (it.value == "KEPT") FlagId("SAVED") else it },
                    option.meters,
                    option.outcome,
                )
            },
            interaction.closesAt,
        )

    private companion object {
        const val SEED = 0L
        const val INVALID = Int.MAX_VALUE
    }
}

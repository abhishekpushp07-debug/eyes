package studio.engine

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.indicator
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.FlagId
import studio.script.model.StatusIndicator
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class IndicatorsTest {
    @Test
    fun permissionAppearsOnlyAfterChoiceAndSurvivesAReopenedSlot() {
        val fixture = sample()
        val allow = OptionDef("Allow", flags = listOf(FlagId("LINKED")))
        val choice = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Connect", null, listOf(allow))
        val steps = listOf(Op.Ask(FIRST), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, steps, listOf(choice)).withHashes()
        val source = SamplePacks { _, _ -> fixture.first to pack }
        val link = StatusIndicator(AssetId("signal"), "Connected", "LINKED-MUTED")
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advance(NOW)
            assertFalse(runBlocking { session.state.indicator(link).first() })
            assertTrue(runBlocking { session.state.indicator(link.copy(condition = "always")).first() })
            session.intent(Intent.Play(Input.Choose(FIRST, FIRST)))
            rig.time.advanceUntilIdle()
            assertEquals(FIRST.inc(), session.journal.inputs.size)
            assertTrue(runBlocking { session.state.indicator(link).first() })
            rig.close(session)
            val reopened = rig.open()
            assertTrue(runBlocking { reopened.state.indicator(link).first() })
            assertFalse(runBlocking { reopened.indicator(Int.MAX_VALUE).first() })
            rig.close(reopened)
        }
    }

    @Test
    fun theDeclaredPermissionFollowsTheRealDialogChoiceAndRestoresTheAnswer() {
        val (title, episode) = sample(referenceId)
        val indicator =
            title.manifest.phone.indicators
                .single { it.icon == StatusIndicator.microphone }
        val choice = assertNotNull(indicator.afterDialog)
        assertEquals("Allow.", choice.option)
        val dialog = episode.interactions.single { it.present == Presentation.DIALOG && it.prompt == choice.prompt }
        val pack = EpisodePack(episode.header, listOf(Op.Ask(FIRST), Op.Lock("End", true)), listOf(dialog)).withHashes()
        val source = SamplePacks { _, _ -> title to pack }
        for ((index, option) in dialog.options.withIndex()) {
            val granted = option.label == choice.option
            SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, source).use { rig ->
                val session = rig.open()
                session.intent(Intent.SetPace(Pace.INSTANT))
                session.intent(Intent.Unlock())
                rig.time.advanceUntilIdle()
                assertFalse(runBlocking { session.selectors.permissionIndicator(choice).first() })
                session.intent(Intent.Play(Input.Choose(FIRST, index)))
                rig.time.advanceUntilIdle()
                assertEquals(granted, runBlocking { session.selectors.permissionIndicator(choice).first() })
                assertFalse(
                    runBlocking {
                        session.selectors
                            .permissionIndicator(
                                choice.copy(episode = choice.episode.inc()),
                            ).first()
                    },
                )
                rig.close(session)
                val reopened = rig.open()
                assertEquals(granted, runBlocking { reopened.selectors.permissionIndicator(choice).first() })
                rig.close(reopened)
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val NOW = 0L
    }
}

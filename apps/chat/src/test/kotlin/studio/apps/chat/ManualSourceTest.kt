package studio.apps.chat

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.ChatCues
import studio.apps.chat.timeline.saveMessage
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.EpisodeId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ManualSourceTest {
    private val source = MediaSessionFixture()
    private val pin = PinDef(PinId("box"), "Box", "Blue sky")

    @Test
    fun savingTheOfferedPhotoUsesOnlyTheGrantAndItsDirectorCue() {
        val pack = offeredPhoto()
        val title = playableTitle(pack)
        ExchangeSlot(title, pack).use { slot ->
            val time = slot.timer
            val session = slot.open()
            unlock(slot, session)
            val graph = InstalledChat(session, title, pack)
            val row =
                session.state.value.view
                    .items(source.context)
                    .filterIsInstance<Item.Bubble>()
                    .single()
            val target = MessageTarget(source.thread, row.seq.toLong())
            val cues = noDuplicateSignals()
            val events = mutableListOf<String>()
            time.observe(session.cues) { events += it.id }
            val count = slot.committed(session).size
            assertEquals(pin.id, graph.host.session.matchingOffer(source.thread, row.seq))
            val save = time.scope.launch { graph.host.saveMessage(target, cues) }
            time.advanceUntilIdle()
            assertTrue(save.isCompleted && !save.isCancelled)
            val pins =
                runBlocking {
                    graph.host.session.pins
                        .first()
                }
            val frame = session.state.value
            assertEquals(count.inc(), frame.committedInputs)
            assertEquals(listOf(Input.PinIt(pin.id)), slot.committed(session).drop(count))
            assertEquals(pin.id, assertNotNull(frame.pinArrival(pin.id)).row.pin)
            assertEquals(setOf(pin.id), pins.held)
            assertTrue(pins.offered.isEmpty() && pins.saved.isEmpty())
            assertEquals(listOf("pin.saved"), events.filter { it == "pin.saved" })
            graph.host.close()
            slot.release(session)
        }
    }

    private fun noDuplicateSignals() =
        ChatCues(source.title.manifest.phone, emptyMap(), { _, _ -> error("duplicate cue") }) { _, _ ->
            error("duplicate touch")
        }

    private fun unlock(
        slot: ExchangeSlot,
        session: TitleSession,
    ) {
        session.intent(Intent.SetPace(Pace.INSTANT))
        slot.timer.advanceUntilIdle()
        session.intent(
            Intent.Unlock(
                session.state.value.director.notices
                    .single(),
            ),
        )
        slot.timer.advanceUntilIdle()
        session.intent(Intent.SetPace(Pace.NORMAL))
        session.intent(Intent.Focus(source.context))
        slot.timer.advanceUntilIdle()
    }

    private fun playableTitle(pack: EpisodePack): TitlePack {
        val before = source.title.manifest
        val episode = EpisodeRef(EpisodeId("e1"), pack.header.episode, "e1.txt")
        val season = SeasonDef(pack.header.season, before.name, listOf(episode))
        val title = TitleManifest(before.id, before.name, before.version, before.engineApi, seasons = listOf(season))
        return source.title.copy(manifest = title)
    }

    private fun offeredPhoto(): EpisodePack {
        val header = source.pack.header
        val peer =
            source.pack.ops
                .filterIsInstance<Op.Say>()
                .first()
        val line = peer.copy(body = Body.Media("photo"), at = StoryInstant(header.date, StoryClock(ZERO)))
        val ops = listOf(Op.Enter(source.context), line, Op.Grant(pin.id, GrantMode.MANUAL), Op.Ask(ZERO))
        val prompt = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        val binding = buildJsonObject { put("source", "message(${source.thread.value}, 00:00, \"photo\")") }
        return EpisodePack(header, ops, listOf(prompt), pins = listOf(pin), direction = mapOf("pin.2" to binding))
    }

    private companion object {
        const val ZERO = 0
    }
}

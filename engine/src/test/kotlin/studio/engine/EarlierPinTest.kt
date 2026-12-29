package studio.engine

import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.evidenceId
import studio.engine.vm.playerEvidence
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What somebody put up last night is still up this morning. The player may keep it then, but only what he had before him. */
internal class EarlierPinTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val words = Target.Message(thread.id, "Before the rain")

    @Test
    fun aLineOfLastNightIsKeptThisMorningAndGivenBack() =
        morning { rig, session, seq ->
            val pin = PlayerPin(thread.id, seq, FIRST)
            session.play(rig, Input.SavePin(thread.id, seq, episode = FIRST))
            session.play(rig, Input.SavePin(thread.id, seq, words, FIRST))
            assertEquals(listOf(pin, pin.copy(part = words)), session.kept())
            rig.close(session)
            val again = rig.open()
            assertEquals(listOf(pin, pin.copy(part = words)), again.kept())
            again.play(rig, Input.DropPin(thread.id, seq, episode = FIRST))
            assertEquals(listOf(pin.copy(part = words)), again.kept())
            rig.close(again)
        }

    @Test
    fun whatHeNeverHadIsRefused() =
        morning { rig, session, seq ->
            val other = Target.Message(thread.id, "Never written")
            val refused =
                listOf(
                    Input.SavePin(thread.id, NOT_THERE, episode = FIRST),
                    Input.SavePin(thread.id, seq, other, FIRST),
                    Input.SavePin(ThreadId("elsewhere"), seq, episode = FIRST),
                    Input.SavePin(thread.id, seq, episode = SECOND),
                    Input.SavePin(thread.id, seq, episode = THIRD),
                    Input.SavePin(thread.id, seq, episode = NONE),
                    Input.SavePin(thread.id, SEED, episode = FIRST),
                    Input.DropPin(thread.id, seq, episode = FIRST),
                )
            for (input in refused) {
                session.play(rig, input)
                assertEquals(emptyList(), session.kept(), "$input")
            }
            session.play(rig, Input.SavePin(thread.id, seq, episode = FIRST))
            assertEquals(listOf(PlayerPin(thread.id, seq, FIRST)), session.kept(), "the same touch on what he did have")
            rig.close(session)
        }

    @Test
    fun theMachineTakesOnlyAnEarlierEpisode() {
        val (title, pack) = sample(episode = SECOND)
        val start = Vm.run(pack, World.start(title, pack)).world
        for (episode in listOf(NONE, SECOND, THIRD)) {
            assertNull(Vm.apply(pack, start, Input.SavePin(thread.id, ROW, episode = episode)).getOrNull(), "$episode")
        }
        assertNull(Vm.apply(pack, start, Input.SavePin(ThreadId("elsewhere"), ROW, episode = FIRST)).getOrNull())
        assertNotNull(Vm.apply(pack, start, Input.SavePin(thread.id, ROW, episode = FIRST)).getOrNull())
    }

    @Test
    fun aFinishedEpisodeRemembersThem() {
        val (title, pack) = sample(episode = SECOND)
        val inputs =
            listOf(
                Input.SavePin(thread.id, ROW, episode = FIRST),
                Input.SavePin(thread.id, ROW, words, FIRST),
                Input.DropPin(thread.id, ROW, episode = FIRST),
                Input.DropPin(thread.id, ROW, words, FIRST),
            )
        val journal = inputs.fold(Journal()) { all, input -> all.append(input) }
        val written = CanonicalJson.encode(Journal.serializer(), journal)
        assertEquals(journal, Json.decodeFromString(Journal.serializer(), written.decodeToString()))
        val world = World.start(title, pack)
        val result = EpisodeResult(Carry(), world.stats)
        val codes = ReplayCodes(title, pack, result)
        val replay = codes.record(CurrentEpisode(world.episode, "", "", journal = journal))
        assertEquals(journal, ReplayCodes(title, pack, result.copy(replay = replay)).journal())
    }

    private fun TitleSession.kept(): List<PlayerPin> =
        state.value.view.raw.inventory.playerPins
            .toList()

    private fun TitleSession.play(
        rig: SaveRig,
        input: Input,
    ) {
        intent(Intent.Play(input))
        rig.time.advanceUntilIdle()
    }

    /** The second evening has begun. The number is that of the line of the first. */
    private fun morning(look: (SaveRig, TitleSession, Int) -> Unit) {
        val line = Op.Say(thread.members.last(), Body.Text("Before the rain"))
        val waits = Op.Say(thread.members.first { it != thread.members.last() }, Body.Text("I am awake"))
        val source =
            SamplePacks { id, number ->
                val said = if (number == FIRST) line else waits
                val ops = listOf(Op.Enter(chat), said, Op.Lock("End", true))
                fixture.first to EpisodePack(sample(id, number).second.header, ops).withHashes()
            }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            val row =
                session.state.value.view
                    .items(chat)
                    .last { it is Item.Bubble }
            session.intent(Intent.StartEpisode(SECOND))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(null))
            rig.time.advance(NOW)
            look(rig, session, row.seq)
        }
    }

    private companion object {
        const val NOW = 0L
        const val SEED = -1
        const val NONE = 0
        const val ROW = 1
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val NOT_THERE = 99
    }
}

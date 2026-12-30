package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
import studio.engine.vm.address
import studio.engine.vm.evidenceId
import studio.engine.vm.playerEvidence
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.StoryInstant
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
    private val found = PinId("P01")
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

    /** The writer named this line as the source of a pin. What the button says about it is not believed. */
    @Test
    fun keptThisMorningItIsTheEvidenceOfLastNight() =
        morning { rig, session, seq ->
            assertEquals(emptySet(), session.evidence())
            session.play(rig, Input.SavePin(thread.id, seq, words, FIRST, evidence = found))
            assertEquals(emptySet(), session.evidence(), "a part is not the line")
            session.play(rig, Input.SavePin(thread.id, seq, episode = FIRST, evidence = PinId("P99")))
            assertEquals(setOf(found), session.evidence())
            rig.close(session)
            val again = rig.open()
            assertEquals(setOf(found), again.evidence())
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
                Input.SavePin(thread.id, ROW, episode = FIRST, evidence = found),
                Input.SavePin(thread.id, ROW, words, FIRST),
                Input.DropPin(thread.id, ROW, episode = FIRST),
                Input.DropPin(thread.id, ROW, words, FIRST),
            )
        val journal = inputs.fold(Journal()) { all, input -> all.append(input) }
        val written = CanonicalJson.encode(Journal.serializer(), journal)
        assertEquals(journal, Json.decodeFromString(Journal.serializer(), written.decodeToString()))
        val world = World.start(title, pack)
        val result = EpisodeResult(Carry(inventory = Inventory().grant(found, ROW)), world.stats)
        val codes = ReplayCodes(title, pack, result)
        val replay = codes.record(CurrentEpisode(world.episode, "", "", journal = journal))
        assertEquals(journal, ReplayCodes(title, pack, result.copy(replay = replay)).journal())
        // A damaged save names a word of two billion letters. It is refused before room is made for it.
        val letters = words.address.length
        val broken = replay.codes.map { if (it == letters) Int.MAX_VALUE else it }.toPersistentList()
        assertTrue(letters in replay.codes)
        assertNull(ReplayCodes(title, pack, result.copy(replay = replay.copy(codes = broken))).journalOrNull())
    }

    private fun TitleSession.kept(): List<PlayerPin> =
        state.value.view.raw.inventory.playerPins
            .toList()

    private fun TitleSession.evidence(): Set<PinId> =
        state.value.view.raw.inventory.pins.keys
            .toSet()

    private fun TitleSession.play(
        rig: SaveRig,
        input: Input,
    ) {
        intent(Intent.Play(input))
        rig.time.advanceUntilIdle()
    }

    /** The second evening has begun. The number is that of the line of the first. */
    private fun morning(look: (SaveRig, TitleSession, Int) -> Unit) {
        val line = Op.Say(thread.members.last(), Body.Text("Before the rain"), StoryInstant(TEN_AT_NIGHT))
        val waits = Op.Say(thread.members.first { it != thread.members.last() }, Body.Text("I am awake"))
        val source =
            SamplePacks { id, number ->
                val said = if (number == FIRST) line else waits
                val ops = listOf(Op.Enter(chat), said, Op.Grant(found, GrantMode.MANUAL), Op.Lock("End", true))
                val from = JsonPrimitive("message(${thread.id.value}, 22:00, \"Before\")")
                val direction =
                    if (number == FIRST) mapOf("pin.2" to JsonObject(mapOf("source" to from))) else emptyMap()
                val pins = listOf(PinDef(found, "The rain", "He knew it"))
                val header = sample(id, number).second.header
                fixture.first to EpisodePack(header, ops, pins = pins, direction = direction).withHashes()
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
        const val TEN_AT_NIGHT = 22 * 60L
        const val SEED = -1
        const val NONE = 0
        const val ROW = 1
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val NOT_THERE = 99
    }
}

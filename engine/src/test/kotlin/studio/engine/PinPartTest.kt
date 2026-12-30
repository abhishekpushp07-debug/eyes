package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.director.Pace
import studio.engine.save.CurrentEpisode
import studio.engine.session.Intent
import studio.engine.session.ReplayCodes
import studio.engine.session.code
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.evidenceId
import studio.engine.vm.playerEvidence
import studio.engine.vm.yields
import studio.engine.world.Item
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.engine.world.PlayerPin
import studio.engine.world.Replay
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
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
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One frame of a film or one phrase of a letter is a pin of its own, beside the whole row and beside other parts. */
internal class PinPartTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val story = PinId("ticket")
    private val frame = Moment(AssetId("clip"), START)
    private val letter = Target.Message(thread.id, "The train: \"nine\"")
    private val phrase = Phrase(letter, "\"nine\"")
    private val row = PlayerPin(thread.id, ROW, FIRST)
    private val pack = proof()
    private val start = Vm.run(pack, World.start(fixture.first, pack)).world

    @Test
    fun everyPartOfOneRowIsAPinOfItsOwn() {
        val parts = listOf(null, frame, phrase, Details(frame))
        val inputs = parts.map { Input.SavePin(thread.id, ROW, it) }
        val all = inputs.fold(start) { world, input -> play(world, input).world }
        assertEquals(parts.map { row.copy(part = it) }, all.inventory.playerPins.toList())
        assertNull(Vm.apply(pack, all, inputs.last()).getOrNull())
        val left = play(all, Input.DropPin(thread.id, ROW, frame)).world
        assertEquals(listOf(null, phrase, Details(frame)), left.inventory.playerPins.map { it.part })
        assertNull(Vm.apply(pack, left, Input.DropPin(thread.id, ROW, frame)).getOrNull())
        assertEquals(parts.size, parts.map { row.copy(part = it).evidenceId }.toSet().size)
        assertNotEquals(WorldHash.of(all), WorldHash.of(left))
    }

    @Test
    fun theNameOfAPartLeadsBackToIt() {
        for (part in listOf(null, frame, phrase, Details(phrase))) {
            val pin = row.copy(part = part)
            assertEquals(pin, playerEvidence(pin.evidenceId.value))
            assertEquals(Input.DropPin(thread.id, ROW, part), Input.DropPin.of(pin.evidenceId))
        }
        assertNull(Input.DropPin.of(story))
        assertEquals("saved:${thread.id.value}:$ROW:$FIRST", row.evidenceId.value)
        val whole = row.evidenceId.value
        val other = "saved:${thread.id.value}:+$ROW:$FIRST"
        val part = row.copy(part = frame).evidenceId.value
        for (raw in listOf(other, "$whole:", "$whole:{}", "$whole:[", "$whole: $part")) {
            assertNull(playerEvidence(raw), raw)
        }
    }

    /** Nobody keeps a picture of a film that this message does not show. */
    @Test
    fun aMessageGivesOnlyPicturesOfItsOwnFilms() {
        fun gives(vararg shown: String): Boolean {
            val body = Body.Media("video", assets = shown.map(::AssetId))
            return Item.Bubble(ROW, null, thread.members.first(), body).yields(thread.id, frame)
        }
        assertTrue(gives("clip"))
        assertFalse(gives("hall"))
        assertTrue(gives(), "it does not say what it shows")
    }

    @Test
    fun partsShareThePlacesOfTheEpisode() {
        val moments = List(PLAYER_PIN_LIMIT) { Moment(AssetId("clip"), it) }
        val full = moments.fold(start) { world, part -> play(world, Input.SavePin(thread.id, ROW, part)).world }
        assertNull(Vm.apply(pack, full, Input.SavePin(thread.id, ROW)).getOrNull())
        val room = play(full, Input.DropPin(thread.id, ROW, moments.first())).world
        assertTrue(row in play(room, Input.SavePin(thread.id, ROW)).world.inventory.playerPins)
    }

    @Test
    fun aRunningAndAFinishedEpisodeKeepTheirParts() {
        val shown = row.copy(part = phrase)
        val inputs =
            listOf(
                Input.SavePin(thread.id, ROW, frame),
                Input.SavePin(thread.id, ROW, phrase),
                Input.SavePin(thread.id, ROW),
                Input.DropPin(thread.id, ROW, frame),
                Input.Present(FIRST_ASK, shown),
                Input.Present(FIRST_ASK, story),
            )
        val end = inputs.fold(start) { world, input -> play(world, input).world }
        val attempt = end.pending.attempt(FIRST_ASK)
        assertEquals(listOf(shown.evidenceId, story), attempt.pins.toList())
        // The part was no proof, although the story's own pin comes from the same row.
        assertEquals(ONE_WRONG, end.stats.unlistedPins)
        val journal = Journal().let { inputs.fold(it) { all, input -> all.append(input) } }
        val saved = CanonicalJson.encode(Journal.serializer(), journal)
        assertEquals(journal, Json.decodeFromString(Journal.serializer(), saved.decodeToString()))
        val result = assertNotNull(end.result)
        val codes = ReplayCodes(fixture.first, pack, result)
        val replay = codes.record(CurrentEpisode(end.episode, "", "", journal = journal))
        assertEquals(journal, ReplayCodes(fixture.first, pack, result.copy(replay = replay)).journal())
    }

    /** Bytes that exist in saves of format 2 must not change. */
    @Test
    fun aPinOfAWholeRowIsWrittenAsBefore() {
        val plain = """{"seq":$ROW,"thread":"${thread.id.value}","type":"save"}"""
        val input: Input = Input.SavePin(thread.id, ROW)
        assertEquals(plain, CanonicalJson.encode(Input.serializer(), input).decodeToString())
        val inputs = listOf(input, Input.DropPin(thread.id, ROW), Input.SavePin(thread.id, ROW))
        val world = (inputs + Input.Present(FIRST_ASK, story)).fold(start) { world, one -> play(world, one).world }
        val episode = CurrentEpisode(world.episode, "", "", journal = Journal().append(input))
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(fixture.first, pack, result).record(episode).codes
        assertEquals(listOf(OLD_SAVE_TAG, thread.id.value.code, ROW), codes.toList())
        // The first book counted the conversations. Its saves still open.
        val old = result.copy(replay = Replay(result.replay.seed, persistentListOf(OLD_SAVE_TAG, FIRST_THREAD, ROW)))
        assertEquals(Journal().append(input), ReplayCodes(fixture.first, pack, old).journal())
    }

    /** Only the session is asked in the real game, so it has to refuse what does not stand there. */
    @Test
    fun theSessionKeepsNoMarkOfWhatNobodySaid() =
        (fixture.first to pack).sessionClock().use { time ->
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(thread.id)))
                .forEach(time::perform)
            val session = time.director
            val before = session.journal
            val nobody = Phrase(Target.Message(thread.id, "nobody"), "nobody")
            session.intent(Intent.Play(Input.SavePin(thread.id, ROW, nobody)))
            time.advanceUntilIdle()
            assertNotNull(session.state.value.lastRejection)
            assertEquals(before, session.journal)
            val mark = Input.SavePin(thread.id, ROW, phrase)
            time.perform(Intent.Play(mark))
            assertEquals(before.append(mark), session.journal)
        }

    private fun play(
        world: World,
        input: Input,
    ): Step = assertNotNull(Vm.apply(pack, world, input).getOrNull(), "$input")

    private fun proof(): EpisodePack {
        val right = OptionDef("That", result = ChoiceResult.RIGHT, pins = listOf(story))
        val question = InteractionDef(Presentation.PROOF, null, Resolution.RETRY, "Which?", null, listOf(right))
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread.id)),
                Op.Say(thread.members.last(), Body.Text(letter.fragment)),
                Op.Grant(story, GrantMode.AUTO),
                Op.Ask(FIRST_ASK),
                Op.Lock("End", true),
            )
        val pins = listOf(PinDef(story, "Ticket", ""))
        return EpisodePack(fixture.second.header, ops, listOf(question), pins = pins).withHashes()
    }

    private companion object {
        const val START = 1_500
        const val ROW = 1
        const val FIRST = 1
        const val FIRST_ASK = 0
        const val FIRST_THREAD = 0
        const val ONE_WRONG = 1
        const val OLD_SAVE_TAG = -5
    }
}

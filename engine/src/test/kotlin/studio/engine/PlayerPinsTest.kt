package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.model.CanonicalJson
import studio.script.model.ir.Body
import studio.script.model.ir.Presentation
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlayerPinsTest {
    private val pack = sample(referenceId).second
    private val search = pack.interactions.indexOfFirst { it.tool == "search" }

    @Test
    fun savedVendorLineAnswersTheReasonSearch() {
        val ask = episodeOneAt { it.block == Block.NeedsChoice(search) }
        val line = ask.messageAt("16:21")
        val saved = ask.save(line)
        val input = roundTrip(Input.Submit(search, line))
        val carried = saved.nextEpisode()
        reject(carried, input)
        reject(carried.save(line), input)
        val answered = validStep(pack, saved.world, input)
        assertTrue(FlagId("WHY") in answered.world.flags)
        val dropped = validStep(pack, saved.world, Input.DropPin(line.thread, line.seq))
        assertFalse(line in dropped.world.inventory.playerPins)
        reject(dropped, input)
    }

    @Test
    fun aRepeatedSequenceInTheNextEpisodeCanBeSavedAndDroppedIndependently() {
        val driver = EngineDriver.forTitle(referenceId)
        driver.start(pack.header.episode)
        val first =
            driver.world.threads.entries
                .first { it.value.items.any { item -> item is Item.Bubble } }
        val seq =
            first.value.items
                .first { it is Item.Bubble }
                .seq
        val old = PlayerPin(first.key, seq, pack.header.episode)
        driver.apply(Input.SavePin(first.key, seq))
        driver.runPolicy(FirstRight)
        val carry = checkNotNull(driver.world.result).carry
        val (title, second) = sample(referenceId, pack.header.episode.inc())
        val start = CheckedVm.run(second, World.start(title, second, carry)).world
        assertTrue(
            start.threads
                .getValue(old.thread)
                .items
                .any { it.seq == old.seq },
        )
        val drop = Input.DropPin(old.thread, old.seq)
        assertTrue(CheckedVm.apply(second, start, drop).problemsOrEmpty().isNotEmpty())
        val saved = validStep(second, start, Input.SavePin(old.thread, old.seq))
        assertEquals(setOf(old, old.copy(episode = second.header.episode)), saved.world.inventory.playerPins)
        val removed = validStep(second, saved.world, drop)
        assertEquals(setOf(old), removed.world.inventory.playerPins)
    }

    @Test
    fun onlyTheBoundPhotoAtTheSameMinuteIsTheStoryProof() {
        val id = PinId("P05")
        val index = pack.interactions.indexOfFirst { def -> def.options.any { id in it.pins } }
        val ask = episodeOneAt { it.block == Block.NeedsChoice(index) }
        val thread =
            ask.world.threads.entries
                .single { (_, state) ->
                    state.items.filterIsInstance<Item.Bubble>().any {
                        it.body is Body.Media && it.at?.clock?.format() == "19:31"
                    }
                }.key
        val messages =
            ask.world.threads
                .getValue(thread)
                .items
                .filterIsInstance<Item.Bubble>()
                .filter { it.at?.clock?.format() == "19:31" }
        val photo = PlayerPin(thread, messages.single { it.body is Body.Media }.seq, pack.header.episode)
        val sameMinute = PlayerPin(thread, messages.single { it.body is Body.Text }.seq, pack.header.episode)
        val unrelated = validStep(pack, ask.save(sameMinute).world, Input.Present(index, sameMinute))
        assertEquals(ask.block, unrelated.block)
        assertEquals(
            ask.world.stats.unlistedPins
                .inc(),
            unrelated.world.stats.unlistedPins,
        )
        val shown = validStep(pack, ask.save(photo).world, roundTrip(Input.Present(index, photo)))
        val expected = validStep(pack, ask.world, Input.Present(index, id))
        assertEquals(expected.world.flags, shown.world.flags)
        assertEquals(expected.block, shown.block)
        assertEquals(expected.world.inventory.pins[id], shown.world.inventory.pins[id])
        assertEquals(
            listOf(id),
            shown.world.pending
                .attempt(index)
                .pins
                .toList(),
        )
    }

    @Test
    fun unlistedBookmarksAreStillEvidenceAndCannotBeRepeated() {
        val index = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        val ask = episodeOneAt { it.block == Block.NeedsChoice(index) }
        val line = ask.messageAt("06:42")
        val input = Input.Present(index, line)
        reject(ask, input)
        val saved = ask.save(line)
        reject(saved.nextEpisode(), input)
        val tried = validStep(pack, saved.world, input)
        assertEquals(ask.block, tried.block)
        assertEquals(
            ask.world.stats.unlistedPins
                .inc(),
            tried.world.stats.unlistedPins,
        )
        reject(tried, input)
    }

    @Test
    fun theSixtyFirstBookmarkNeedsAFreeSlot() {
        val ask = episodeOneAt { it.block == Block.NeedsChoice(search) }
        val messages =
            ask.world.threads.entries
                .flatMap { (thread, state) ->
                    state.items.filterIsInstance<Item.Bubble>().map { PlayerPin(thread, it.seq, pack.header.episode) }
                }.take(LIMIT.inc())
        assertEquals(LIMIT.inc(), messages.size)
        val full = messages.take(LIMIT).fold(ask) { step, pin -> step.save(pin) }
        assertEquals(LIMIT, full.world.inventory.playerPins.size)
        val next = messages.last()
        assertEquals(
            LIMIT.inc(),
            full
                .nextEpisode()
                .save(next)
                .world.inventory.playerPins.size,
        )
        reject(full, Input.SavePin(next.thread, next.seq))
        val first = messages.first()
        val room = validStep(pack, full.world, Input.DropPin(first.thread, first.seq))
        assertTrue(
            next in
                room
                    .save(next)
                    .world.inventory.playerPins,
        )
    }

    private fun Step.nextEpisode(): Step =
        copy(world = world.copy(episode = world.episode.copy(episode = world.episode.episode.inc())))

    private fun Step.save(pin: PlayerPin) = validStep(pack, world, Input.SavePin(pin.thread, pin.seq))

    private fun reject(
        step: Step,
        input: Input,
    ) {
        val issue = CheckedVm.apply(pack, step.world, input).problemsOrEmpty().single()
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, issue.code)
    }

    private fun roundTrip(input: Input): Input {
        val encoded = CanonicalJson.encode(Input.serializer(), input)
        val decoded = Json.decodeFromString(Input.serializer(), encoded.decodeToString())
        assertEquals(input, decoded)
        return decoded
    }

    private companion object {
        const val LIMIT = 60
    }
}

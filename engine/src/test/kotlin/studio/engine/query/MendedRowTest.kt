package studio.engine.query

import kotlinx.serialization.json.JsonObject
import studio.engine.director.DirectorSnapshot
import studio.engine.forTitle
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.rebuild
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack
import studio.script.model.story.LedgerTable
import studio.script.model.story.WatchTable
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * An update mends a row of who reads what or of who knows what, and somebody has answered already. The harshest case is
 * the whole table gone: nothing on the screen would offer his answer any more. The save opens where he was, and it stands.
 */
internal class MendedRowTest {
    /** Where he was after an input, and everything he had given until then. */
    private class Stop(
        val step: Step,
        val given: Journal,
    )

    @Test
    fun theWayHeToldItStands() = stands("p53", "channel", WatchTable.NAME)

    @Test
    fun theNameHeGaveStands() = stands("p61", "leak", LedgerTable.NAME)

    private fun stands(
        id: String,
        tool: String,
        table: String,
    ) {
        val (title, pack) = sample(id)
        val asked = pack.interactions.indices.filter { pack.interactions[it].tool == tool }
        val mended = pack.withTables(pack.tables, mapOf(table to JsonObject(emptyMap())))
        assertTrue(table in pack.direction, "the table is there before the update")
        for (option in asked.flatMap { pack.interactions[it].options.indices }.toSet()) {
            val after = evening(id, option).filter { stop -> stop.given.inputs.any { it.answers(asked) } }
            assertTrue(after.isNotEmpty(), "$tool, $option: nobody has answered")
            for (stop in after) {
                val opened = assertNotNull(rebuild(title, mended, stop.saved(title, pack), NO_SEED).getOrNull())
                assertNull(opened.notice, "$tool, $option: the evening began again")
                assertEquals(stop.step.block, opened.step.block)
                assertEquals(stop.step.world, opened.step.world)
            }
        }
    }

    private fun Input.answers(asked: List<Int>) =
        when (this) {
            is Input.Submit -> interaction in asked
            is Input.Choose -> interaction in asked
            else -> false
        }

    private fun Stop.saved(
        title: TitlePack,
        pack: EpisodePack,
    ): SaveFile {
        val seen = DirectorSnapshot(revealed = step.world.seq, ended = step.block == Block.Ended)
        val header = pack.header
        val key = step.world.episode
        val now =
            CurrentEpisode(key, header.contentHash, header.structureHash, journal = given, director = seen)
        val bytes = SaveCodec.encode(SaveFile(title.manifest.id, title.manifest.version, current = now))
        return assertNotNull(SaveCodec.decode(bytes).getOrNull())
    }

    /** A question that is a tool gets a thing from the hand and not a number. */
    private fun evening(
        id: String,
        option: Int,
    ): List<Stop> {
        val stops = mutableListOf<Stop>()
        val driver =
            EngineDriver.forTitle(id) { step, input ->
                val last = stops.lastOrNull()
                val given =
                    if (input == null ||
                        last == null
                    ) {
                        Journal()
                    } else {
                        last.given.append(input, last.step.world, step)
                    }
                stops.add(Stop(step, given))
            }
        driver.start(FIRST)
        driver.runPolicy { (_, pack), step ->
            when (val now = step.block) {
                Block.NeedsSend -> Input.Send
                is Block.NeedsChoice -> pack.interactions[now.interaction].answer(now.interaction, option)
                else -> null
            }
        }
        return stops
    }

    private fun InteractionDef.answer(
        index: Int,
        wanted: Int,
    ): Input {
        val option = wanted.coerceAtMost(options.lastIndex)
        val hand = options[option].targets.firstOrNull().takeIf { present == Presentation.TOOL }
        return hand?.let { Input.Submit(index, it) } ?: Input.Choose(index, option)
    }

    private companion object {
        const val FIRST = 1
        const val NO_SEED = 0L
    }
}

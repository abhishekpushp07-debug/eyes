package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Pace
import studio.engine.query.film
import studio.engine.query.filmQuestion
import studio.engine.query.wall
import studio.engine.session.Intent
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.FeedCamera
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.WallClock
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable

/** The wall opens with a wrong clock until the message that tells of it was shown, and not one message sooner. */
@Suppress("MagicNumber") // Nothing, or the first question.
internal class WallToldTest {
    private val sample = sample()
    private val thread =
        sample.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val sender =
        thread.members.first { id ->
            sample.first.cast.contacts
                .first { it.id == id }
                .kind != ContactKind.ME
        }

    @Test
    fun theClockIsSetRightOnceItsMessageWasShown() {
        val cameras =
            mapOf(
                "gate" to FeedCamera(QUIET, FAST),
                "store" to FeedCamera(QUIET, FAST, told = SAID),
                "ramp" to FeedCamera(QUIET, FAST, told = AFTER),
                "hall" to FeedCamera(QUIET, FAST, told = LOST),
                "yard" to FeedCamera(QUIET, FAST, known = true),
            )
        val feeds = cameras.map { (id, camera) -> WallFeed(id, id, camera) }
        val spec = WallSpec("north", WALL, WallSpan(StoryInstant(0), LENGTH), feeds)
        open(spec).use { time ->
            val frame = time.director.state.value
            val shifts = listOf(0, FAST, 0, 0, FAST)
            assertEquals(shifts, assertNotNull(frame.wall("north")).shifts())
            assertEquals(
                shifts,
                time.director
                    .filmQuestion(frame)
                    ?.wall
                    ?.shifts(),
            )
        }
    }

    /** The line that a typed log begins with brings the film as well, in this episode or in an earlier one. */
    @Test
    fun aTypedLineBringsItsFilmAndNoLineBefore() {
        val films = mapOf("yard" to SAID, "ramp" to AFTER, "older" to -1, "never" to null)
        val strip = FilmStrip(AssetId("strip"), 1, 1)
        val table =
            films.map { (id, item) ->
                FilmDef(AssetId(id), FilmSize(9, 3, 4, 3), FilmStills(QUIET, strip), item = item)
            }
        val spec = WallSpec("north", WALL, WallSpan(StoryInstant(0), LENGTH), emptyList())
        open(spec, FilmTable(table)).use { time ->
            val frame = time.director.state.value
            assertEquals(setOf("yard", "older"), films.keys.filter { frame.film(AssetId(it)) != null }.toSet())
        }
    }

    private fun WallClock.shifts(): List<Long> = wall.feeds.map(::shift)

    private fun say(words: String): Op = Op.Say(sender, Body.Text(words))

    private fun open(
        wall: WallSpec,
        films: FilmTable = FilmTable(),
    ): SessionClock {
        val camera = Target.Hotspot(AssetId("north"), "gate")
        val option = OptionDef("The gate", result = ChoiceResult.RIGHT, targets = listOf(camera))
        val ask = InteractionDef(Presentation.TOOL, "film", Resolution.COMMIT, "Where?", null, listOf(option))
        val (filmed, store, ramp) = listOf("All that was filmed", "The store is fast", "So is the ramp").map(::say)
        val ops = listOf(Op.Enter(chat), filmed, store, Op.Ask(0), ramp, Op.Lock("End", true))
        val direction =
            mapOf(
                "choice.${ops.indexOf(Op.Ask(0))}" to buildJsonObject { put("artifact", "wall(north)") },
                "walls" to WallTable.TABLE.encode(WallTable(listOf(wall))),
                "films" to FilmTable.TABLE.encode(films),
            )
        return (sample.first to EpisodePack(sample.second.header, ops, listOf(ask), direction = direction))
            .sessionClock()
            .also { time ->
                time.perform(Intent.SetPace(Pace.INSTANT))
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(chat))
                assertNotNull(time.director.state.value.interaction)
            }
    }

    private companion object {
        val QUIET = AssetId("quiet")
        const val WALL = 1
        const val SAID = 2
        const val AFTER = 4

        /** No operation of this pack. */
        const val LOST = 99
        const val FAST = 240_000L
        const val LENGTH = 600_000L
    }
}

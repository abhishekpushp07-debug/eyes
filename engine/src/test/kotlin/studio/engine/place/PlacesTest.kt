package studio.engine.place

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.place.Places.Ask
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.scene.SpotOpens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed room.
internal class PlacesTest {
    private val cell = PlaceSample.cell
    private val touch = PlaceSample.ask(spot("sack"), spot("box"))

    private fun spot(name: String) = Target.Hotspot(cell.id, name)

    private val SessionClock.now: SessionState get() = director.state.value

    private fun play(
        question: InteractionDef = touch,
        check: SessionClock.() -> Unit,
    ) {
        PlaceSample.episode(question).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.check()
        }
    }

    private fun SessionClock.hold() = perform(Intent.Play(Input.Choose(0, 0)))

    private fun SessionClock.answer(target: Target) = perform(Intent.Play(Input.Submit(1, target)))

    @Test
    fun nothingIsThereBeforeThePin() =
        play {
            assertEquals(emptyList(), Places.held(now))
            assertNull(Places.question(now, cell))
            assertNull(Places.opens(now, cell, "sack"), "a room that is not held is shut")
            hold()
            assertEquals(listOf(cell.id), Places.held(now).map { it.id })
        }

    @Test
    fun aHeldPlaceIsTheSameInstanceInEveryFrameAndTellsNothingAboutItsLinks() =
        play {
            hold()
            val shown = Places.held(now).single()
            assertEquals(cell.things.spots.map { it.label }, shown.things.spots.map { it.label })
            assertTrue(shown.things.spots.all { it.opens == null })
            answer(spot("sack"))
            assertSame(shown, Places.held(now).single())
        }

    @Test
    fun aThingOpensItsPinOnlyOnceThePlayerHoldsIt() =
        play {
            hold()
            assertNull(Places.opens(now, cell, "box"))
            assertEquals(SpotOpens.Note("Empty"), Places.opens(now, cell, "sack"))
            assertNull(Places.opens(now, cell, "nobody"))
            answer(spot("sack"))
            assertEquals(SpotOpens.Pin(PlaceSample.later), Places.opens(now, cell, "box"))
        }

    @Test
    fun aFileOpensOnlyWhenThePhoneShowsIt() =
        play {
            hold()
            assertNull(Places.opens(now, cell, "book"))
            assertNull(Places.opens(now, cell, "book", FileDirectory(emptyList(), emptyList())))
            val details = FileDetails("all", "List", StoryDate(2028, 1, 1))
            val file = FileDef(PlaceSample.list, details, FileContent.OldChat(ThreadId("x")), FileVisibility.Always)
            val shown = FileDirectory(emptyList(), listOf(file))
            assertEquals(SpotOpens.File(PlaceSample.list), Places.opens(now, cell, "book", shown))
        }

    @Test
    fun aQuestionSaysWhatToDoAndIsGoneOnceItIsAnswered() {
        val tape = checkNotNull(Places.answer(cell, Ask.TAPE, listOf("gap-left", "gap-right")))
        for ((ask, target) in mapOf(Ask.TOUCH to spot("sack"), Ask.STAND to spot("a"), Ask.TAPE to tape)) {
            play(PlaceSample.ask(target)) {
                assertNull(Places.question(now, cell), "the question is not there yet")
                hold()
                assertEquals(Places.Question(1, ask), Places.question(now, Places.held(now).single()))
                answer(target)
                assertNull(Places.question(now, cell))
            }
        }
    }

    @Test
    fun aQuestionAboutSomethingElseIsNotAskedInThePlace() {
        for (other in listOf(
            null,
            Target.Pin(PlaceSample.key),
            spot("nobody"),
            Target.Hotspot(PlaceSample.list, "box"),
        )) {
            play(PlaceSample.ask(other)) {
                hold()
                assertNull(Places.question(now, cell))
            }
        }
    }

    @Test
    fun theTapeReadsTheSameFromBothEnds() {
        val there = Places.reading(cell, "gap-left", "gap-right")
        assertEquals(Places.Reading("gap-left", "gap-right", 60), there)
        assertEquals(there, Places.reading(cell, "gap-right", "gap-left"))
        assertNull(Places.reading(cell, "gap-left", "gap-left"))
        assertNull(Places.reading(cell, "gap-left", "box"), "a thing is not a point of the tape")
    }

    @Test
    fun theSameNamesGiveTheSameTargetAndWrongNamesGiveNone() {
        val ends = listOf("gap-left", "gap-right")
        assertEquals(assertNotNull(Places.answer(cell, Ask.TAPE, ends)), Places.answer(cell, Ask.TAPE, ends.reversed()))
        assertNotEquals(
            Places.answer(cell, Ask.TAPE, ends),
            Places.answer(cell, Ask.TAPE, listOf("box-left", "box-right")),
        )
        assertEquals(spot("box"), Places.answer(cell, Ask.TOUCH, listOf("box")))
        assertEquals(spot("a"), Places.answer(cell, Ask.STAND, listOf("a")))
        val refused =
            listOf(
                Ask.TOUCH to listOf("a"),
                Ask.TOUCH to listOf("gap-left"),
                Ask.TOUCH to listOf("box", "sack"),
                Ask.STAND to listOf("box"),
                Ask.TAPE to listOf("gap-left"),
                Ask.TAPE to ends + "box-left",
                Ask.TAPE to listOf("gap-left", "nobody"),
            )
        for ((ask, names) in refused) assertNull(Places.answer(cell, ask, names), "$ask $names")
    }
}

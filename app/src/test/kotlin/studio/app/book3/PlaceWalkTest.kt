package studio.app.book3

import android.graphics.Bitmap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.SliceTwin
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.story.placeEntries
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The player's walk: from the first message to the last through the screens that a player has, with a finger that finds
 * nothing, an answer that is wrong and a look at the pin. The three tiers and the bare drawing end in the world of the
 * engine alone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = WalkApp::class,
    shadows = [DrawnModel::class],
    qualifiers = "w360dp-h640dp-mdpi",
)
internal class PlaceWalkTest {
    @get:Rule
    val frames = ActivityFrames()

    private val folder = Fixtures.repoRoot().resolve("build/titles/p68").toFile()
    private val id = TitleId("p68")
    private val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())
    private val pack =
        PackExpectation(id, SeasonId("s1"), FIRST, title.cast).let {
            assertNotNull(PackReader.read(folder.resolve("s1/e01.pack").readBytes(), it).getOrNull())
        }
    private val place =
        pack
            .placeEntries()
            .values
            .single()
            .place

    private val glass by lazy { WalkGlass(folder, title, place) }

    @Test
    fun inTheModel() = walk(WalkTier.FULL)

    @Test
    fun inTheRounds() = walk(WalkTier.ROUND)

    @Test
    @Config(application = RoundlessApp::class)
    fun inTheStills() = walk(WalkTier.STILL)

    @Test
    @Config(application = BareApp::class)
    fun onTheDrawing() = walk(WalkTier.DRAWING)

    private fun walk(tier: WalkTier) =
        SlicePlayer(frames).use { phone ->
            val stations = mutableListOf<Bitmap>()
            PlaceWalk(PlaceWalker(phone, tier), glass) { stations += it.withLines(place, tier) }.run()
            assertEquals(alone(), assertNotNull(phone.session.debugHash()), "another world in $tier")
            rows[tier] = stations
            if (rows.keys.containsAll(WalkTier.entries)) walkSheet(rows)
        }

    /** The same answers without any screen. The three questions of the title ask in the order of [Ask]. */
    private fun alone(): String {
        val twin = SliceTwin(title, pack)

        fun give(
            ask: Ask,
            vararg names: String,
        ) = twin.apply(Input.Submit(ask.ordinal, assertNotNull(Places.answer(place, ask, names.toList()))))
        give(Ask.TOUCH, "square")
        give(Ask.STAND, "c")
        give(Ask.TAPE, "crate-a", "crate-b")
        give(Ask.TAPE, "hatch-b", "hatch-c")
        twin.apply(Input.Send)
        assertTrue(twin.done)
        return twin.hash
    }

    private companion object {
        const val FIRST = 1
        val rows = mutableMapOf<WalkTier, List<Bitmap>>()
    }
}

/** The way through all of it. [station] gets a picture wherever a player stops and looks. */
private class PlaceWalk(
    private val walker: PlaceWalker,
    private val glass: WalkGlass,
    private val station: (Bitmap) -> Unit,
) {
    private val phone get() = walker.phone

    fun run() {
        walker.start()
        look()
        whereItStood()
        walker.nextQuestion()
        look()
        whereOneMustStand()
        walker.nextQuestion()
        look()
        theCrateAlone()
        walker.nextQuestion()
        thePin()
        theHatch()
        walker.nextQuestion()
        look()
        phone.tap("last words", "Send")
        phone.advanceUntil("end") { phone.state.status == SessionStatus.EPISODE_ENDED }
        walker.rest()
        look()
    }

    private fun look() = station(phone.photograph())

    private fun look(stand: String) {
        sees(stand)
        look()
    }

    private fun sees(stand: String) {
        val expected = if (walker.tier == WalkTier.DRAWING) "${walker.tier}" else "$stand ${walker.tier}"
        assertEquals(expected, glass.sees(phone.photograph(), phone.picture()))
    }

    private fun whereItStood() {
        walker.enter()
        walker.go("A")
        walker.finger(Spot.FLOOR)
        assertTrue(phone.reads("Nothing") && phone.reads("Touch it in the picture"))
        walker.finger(Spot.SQUARE)
        assertTrue(phone.reads("Clean square in the dust"))
        assertFalse(phone.reads("Nothing"), "the word lies on what he found")
        look("a")
        walker.confirm()
    }

    private fun whereOneMustStand() {
        walker.enter()
        assertTrue(phone.reads("Choose where to stand"))
        walker.go("C")
        assertTrue(phone.reads("C, under the window"))
        look("c")
        walker.confirm()
    }

    private fun theCrateAlone() {
        walker.enter()
        walker.go("B")
        walker.finger(Spot.CRATE_A)
        walker.finger(Spot.CRATE_B)
        assertTrue(phone.reads(CRATE))
        phone.tap("shelf", "Keep")
        look("b")
        walker.confirm()
    }

    /** From the chat to the pin, into its room and all the way back. */
    private fun thePin() {
        phone.tap("pins", "Evidence items: 2")
        walker.rest()
        phone.tap("card", ROOM)
        walker.rest()
        assertTrue(phone.reads("Open"), "nobody takes a drawing for a door")
        look()
        walker.enter(ROOM)
        assertTrue(phone.reads("Back") && !phone.reads(PlaceWalker.CONFIRM))
        sees("b")
        phone.tap("way back", "Back")
        walker.rest()
        assertTrue(phone.reads("The whole room as a scan"))
    }

    private fun theHatch() {
        walker.backToTheQuestion()
        assertTrue(phone.reads(CRATE), "what he kept is gone")
        walker.go("D")
        walker.finger(Spot.HATCH_C)
        walker.finger(Spot.HATCH_B)
        assertTrue(phone.reads("70 cm"))
        look("d")
        walker.confirm()
    }

    private companion object {
        const val ROOM = "The store room"
        const val CRATE = "100 cm, Crate"
    }
}

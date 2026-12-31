@file:Suppress("MagicNumber") // Frames of 16 ms, places on a glass of 360 by 640 and hours of the practice title.

package studio.app.book3

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Bitmap
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.app.Disturbance
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.app.walk.HeldPhone
import studio.app.walk.WalkApp
import studio.app.walk.WalkCase
import studio.app.walk.WalkStage
import studio.app.walk.Way
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.vm.Input
import studio.kernel.PhoneId
import studio.kernel.TitleId
import kotlin.math.abs
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * One lead's phone leaves the hand and the next one comes up, in the whole app. A clock and not a picture says so: each frame is
 * read while it is drawn. The names on a phone change with it, and nothing that carries the change may start anew with them.
 */
@Config(
    application = HandOverFramesTest.App::class,
    qualifiers = "w360dp-h640dp-mdpi",
    shadows = [CountedSounds::class],
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class HandOverFramesTest : WalkCase() {
    internal class App : WalkApp(TitleId("three")) {
        override fun source(): PackSource = PaintedPhones(super.source())
    }

    private val ash = PhoneId("ash")
    private val kit = PhoneId("kit")
    private val nell = PhoneId("nell")
    private val walls = mutableMapOf<PhoneId, Color>()

    @Test
    fun everyChangeOfTheEpisodeIsSeenFromItsFirstFrameToItsLast() =
        stage { stage ->
            stage.enter()
            stage.change(ash, kit, WHOLE, listOf("09:10"), "This is Kit from the shop's phone. It is 09:10.")
            stage.change(kit, ash, WHOLE, listOf("09:12"), "This is Ash's phone. It is 09:12.")
            val back = "This is Nell's phone. It is 09:10. The clock went back. 2 messages came."
            stage.change(ash, nell, BRIEF, listOf("09:20", "09:10"), back)
            // Joe holds her phone for a while: the same phone is laid down and taken up.
            stage.change(nell, nell, BRIEF, listOf("09:30"), "This is Nell's phone. It is 09:30.")
            stage.change(nell, kit, BRIEF, listOf("09:35"), "This is Kit's phone. It is 09:35. One message came.")
            assertEquals(3, walls.values.toSet().size, "Three walls")
        }

    private fun WalkStage.change(
        from: PhoneId,
        to: PhoneId,
        whole: Int,
        hours: List<String>,
        line: String,
    ) {
        val name = "${from.value} to ${to.value}, ${hours.last()}"
        val before = goOnUntilTheHandChanges()
        assertEquals(to, Phones.inHand(player.state)?.phone)
        val strip = FilmStrip(10)
        val film =
            List(whole + REST) { frame ->
                val moment = look { if (frame % (whole / 9) == 0) strip.add(it) }
                frames.step()
                moment
            }
        strip.save(name)
        val moving = film.takeWhile { !it.opens }
        assertTrue(abs(moving.size - whole) <= 3, "$name: it takes ${moving.size} frames")
        System.out.appendLine(moving.laidDownAndTakenUp(name, from, to, whole))
        val alone = moving.count { it.isDark && it.hours.any { hour -> hour.seen > 0.9f } }
        assertTrue(alone * WHOLE / whole >= 33, "$name: the hour is alone for $alone frames")
        // A clock that goes back is seen at the old hour first, and then its figures run.
        val figures = moving.flatMap { it.hours }.mapNotNull { it.text }.distinct()
        assertEquals(hours, listOf(figures.first(), figures.last()).distinct(), name)
        assertEquals(figures.sortedDescending(), figures, name)
        val lit = whole * 1_900 / 2_400
        assertTrue(
            moving.take(lit - 2).all { it.page <= Moment.UNSEEN },
            "$name: a word of the page shines in the dark",
        )
        assertTrue(moving.drop(1).all { it.said == listOf(line) }, "$name: ${moving.map { it.said }.distinct()}")
        assertEquals(1, moving.last().clicks - before, "$name: clicks")
        takenUp(name, film.drop(moving.size), moving.last(), to, hours.last())
    }

    /** The figures of the dark have become its clock, and it lies there as the player knows it. */
    private fun WalkStage.takenUp(
        name: String,
        held: List<Moment>,
        last: Moment,
        phone: PhoneId,
        hour: String,
    ) {
        for (moment in held) {
            assertEquals(emptyList(), moment.cases, name)
            assertEquals(listOf(hour), moment.hours.map { it.text }, name)
            assertEquals(1f, moment.hours.single().seen, name)
        }
        val jump =
            abs(
                held
                    .first()
                    .hours
                    .single()
                    .place.top -
                    last.hours
                        .last()
                        .place.top,
            )
        assertTrue(jump < 2, "$name: its clock jumps by $jump")
        look { glass ->
            val edge = Color(glass.getPixel(1, glass.height - 1))
            assertTrue(edge like PaintedPhones.case(phone), "$name: the case is $edge")
            val wall = Color(glass.getPixel(20, 330))
            assertTrue(wall like walls.getOrPut(phone) { wall }, "$name: the wall is $wall")
        }
    }

    private infix fun Color.like(other: Color) =
        abs(red - other.red) < 0.02f && abs(green - other.green) < 0.02f && abs(blue - other.blue) < 0.02f

    /** The finger of somebody who only wants to go on. Gives the sounds that were played before the change. */
    private fun WalkStage.goOnUntilTheHandChanges(): Int {
        val hand = Phones.inHand(player.state)?.since
        repeat(PATIENCE) {
            val played = CountedSounds.played
            goOn()
            if (Phones.inHand(player.state)?.since != hand) return played
        }
        error("The story brings no other phone")
    }

    private fun WalkStage.goOn() {
        val now = player.state
        val notice = now.director.notices.lastOrNull()
        val asked = now.interaction
        val move =
            when {
                now.director.locked -> return unlock()
                now.director.mode == DirectorMode.WAITING_FOCUS -> Intent.Focus(checkNotNull(notice).context)
                now.director.ready != null -> Intent.Play(Input.Send)
                asked != null && now.director.mode == DirectorMode.IDLE -> Intent.Play(Input.Choose(asked.index, 0))
                else -> null
            }
        move?.let(player.session::intent)
        glass.pause(PAUSE)
    }

    private fun WalkStage.unlock() {
        val lock = player.nodes().firstOrNull { "Unlock" in it.labels() }?.action()
        if (lock != null) assertTrue(lock())
        glass.pause(PAUSE)
    }

    private fun WalkStage.look(keep: (Bitmap) -> Unit = {}): Moment {
        val glance = Glance.at(player.root, keep)
        val nodes = player.nodes()
        val said =
            nodes.flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.filter {
                "phone. It is" in
                    it
            }
        return Moment(glance, said, nodes.any { "Unlock" in it.labels() && it.action() != null }, CountedSounds.played)
    }

    /** His chat stood open when the phone was laid down. Nobody finds a word of it on the next one, and each has its own names. */
    @Test
    fun nothingOfTheOldPhoneIsLeftOnTheNewOne() =
        stage { stage ->
            stage.enter()
            val way = Way(stage.glass, stage.title.pack, stage.words) { stage.player.state }
            way.toQuestion()
            val chat = stage.words()
            assertTrue(chat.any { it.startsWith("Kit from the s") }, "$chat")
            stage.goOnUntilTheHandChanges()
            repeat(WHOLE + REST) { frames.step() }
            stage.unlock()
            val after = List(40) { stage.words().also { frames.step() } }.flatten().toSet()
            assertEquals(emptySet(), after intersect chat.filter { it.length > 8 }.toSet())
            way.toQuestion()
            assertContains(stage.words(), "Ash")
            assertTrue(stage.words().none { "from the s" in it })
        }

    private fun WalkStage.words(): Set<String> =
        look()
            .words
            .filter { it.seen > Moment.UNSEEN }
            .mapNotNull { it.text }
            .toSet()

    /** He sleeps in the middle of it, and the process is ended. The right phone lies there, locked, at its hour. */
    @Test
    fun aKillInTheMiddleEndsOnTheNewPhone() =
        stage { stage ->
            stage.enter()
            stage.goOnUntilTheHandChanges()
            repeat(40) { frames.step() }
            assertTrue(stage.look().cases.any { it.first == ash }, "The old phone is on its way down")
            stage.player.disturb(Disturbance.RECREATE) {}
            stage.player.settle(60)
            val now = stage.look()
            assertEquals(listOf("09:10"), now.hours.map { it.text })
            assertTrue(now.opens)
            stage.look { assertTrue(Color(it.getPixel(1, it.height - 1)) like PaintedPhones.case(kit)) }
        }

    @Test
    fun withoutMotionItIsACutWithItsBreath() =
        stage(HeldPhone("still", settings = { it.copy(reduceMotion = true) })) { stage ->
            stage.enter()
            val before = stage.goOnUntilTheHandChanges()
            val strip = FilmStrip(10)
            val film = List(60) { frame -> stage.look { if (frame % 6 == 0) strip.add(it) }.also { frames.step() } }
            strip.save("still")
            assertTrue(film.all { it.cases.isEmpty() }, "Nothing moves")
            assertTrue(film.all { it.opens }, "The first touch counts at once")
            // The glass goes black in one frame, and out of the black the other phone shines up in its place.
            assertEquals(0f, film.first().page)
            assertTrue(film.zipWithNext().all { (dark, light) -> light.page >= dark.page })
            assertEquals(38, film.indexOfFirst { it.page == 1f }, "Frames until it is there")
            val hours = film.flatMap { it.hours }.map { it.text to it.place }.distinct()
            assertEquals(listOf("09:10"), hours.map { it.first })
            assertEquals(1, film.last().clicks - before)
        }

    @Test
    fun aReaderHearsOfItOnce() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        val service = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        shadowOf(manager).run {
            setEnabledAccessibilityServiceList(listOf(service))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }

        fun told() =
            shadowOf(manager).sentAccessibilityEvents.count {
                it.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED && it.className == View::class.java.name
            }
        stage { stage ->
            stage.enter()
            for (line in listOf(
                "This is Kit from the shop's phone. It is 09:10.",
                "This is Ash's phone. It is 09:12.",
            )) {
                stage.goOnUntilTheHandChanges()
                val before = told()
                val heard = (1..WHOLE + REST).map { frames.step().let { told() - before } }
                assertEquals(1, heard.last(), line)
                assertTrue(heard.indexOf(1) in 0..93, "Before the other phone rises")
                assertEquals(listOf(line), stage.look().said)
            }
        }
    }

    private companion object {
        /** Of 16 ms. From the third change on it is half as long. */
        const val WHOLE = 150
        const val BRIEF = 75
        const val REST = 20
        const val PATIENCE = 90
        const val PAUSE = 352L
    }
}

package studio.surfaces.paper

import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLight
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.paper.HandTilt
import studio.ui.phone.paper.LocalHandTilt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The lamp under a real finger, in a hand that tilts the phone, and for somebody who hears the page. */
@Suppress("MagicNumber") // Ways of a finger in pixels, and how far a phone is tilted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LampHandsTest {
    private val phone = Phone()
    private val owner = Owner()
    private lateinit var view: View

    @After
    fun readerOff() = reader(false)

    @Test
    fun aFingerAcrossTheSheetLaysTheLampBesideIt() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            play(tier) {
                val middle = nodes().single { it.description == "Pad" }.boundsInRoot.center
                // 144 of the 360 dp of a small phone lead from overhead to the rim, and so on every width.
                drag(middle, Offset(-150f, 0f))
                assertEquals("Low lamp on the left", stop(), "$tier")
                assertEquals(listOf(NUMBER, TIME), places(), "$tier")
                drag(middle, Offset(150f, 0f))
                drag(middle, Offset(0f, -150f))
                assertEquals("Low lamp at the top", stop(), "$tier")
                assertEquals(listOf(NUMBER), places(), "$tier")
            }
        }
    }

    @Test
    fun aTiltedPhoneMovesTheLampUnlessMotionIsReduced() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            for ((still, seen) in listOf(false to listOf(NUMBER, TIME), true to emptyList())) {
                play(tier, still) {
                    nodes()
                    phone.tilt(-0.9f, 0f)
                    assertEquals(seen, places(), "$tier, reduced motion: $still")
                    assertEquals(!still, phone.followed)
                }
            }
        }
    }

    /** Put down and taken up again the phone lies otherwise in the hand. The lamp hangs where it hung. */
    @Test
    fun afterAPauseTheLampHangsWhereItHung() =
        play(still = false) {
            phone.tilt(-0.9f, 0f)
            assertEquals("Low lamp on the left", stop())
            owner.goTo(Lifecycle.State.STARTED)
            nodes()
            assertEquals(false, phone.followed)
            owner.goTo(Lifecycle.State.RESUMED)
            nodes()
            phone.tilt(0f, 0f)
            assertEquals("Low lamp on the left", stop())
            phone.tilt(0.9f, 0f)
            assertEquals("Lamp overhead", stop())
        }

    /** Who hears the page would hear another one at every turn of the wrist. For them the lamp goes where it is sent and stays. */
    @Test
    fun forSomebodyWhoHearsThePageTheLampStaysHoweverThePhoneIsHeld() {
        reader(true)
        play(still = false) {
            assertEquals(false, phone.followed)
            nodes().single { it.clickable && it.description == "Low lamp on the left" }.activate()
            advance(LONG)
            assertEquals("Low lamp on the left. $NUMBER. $TIME", spoken())
            assertEquals(listOf(NUMBER, TIME), places())
        }
    }

    @Test
    fun aReaderTurnedOnLateSaysTheLightTheSheetStandsIn() =
        play(still = false) {
            phone.tilt(-0.9f, 0f)
            assertEquals(listOf(NUMBER, TIME), places())
            reader(true)
            nodes()
            assertEquals(false, phone.followed)
            assertEquals("Low lamp on the left. $NUMBER. $TIME", spoken())
            assertEquals(listOf(NUMBER, TIME), places())
        }

    /** No sensor, less motion, a reader running. He hears at once what each lamp shows, and the line he begins with is one he can follow. */
    @Test
    fun whoOnlyHearsThePageFindsWhatWasPressedIntoItAndEveryTouchBringsHimOn() {
        reader(true)
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            val cost =
                PaperLight.entries.associateWith { side ->
                    val sent = mutableListOf<Target>()
                    val dent = PaperSample.number.run { PaperDent(id, text, place, listOf(side)) }
                    val desk = PaperSample.desk(PaperSample.pressed(dent)) { sent += it }
                    var touches = 0
                    play(tier, tilt = null, desk = desk) {
                        fun touch(name: String) {
                            nodes().single { it.clickable && name in listOf(it.description, it.label) }.activate()
                            advance(LONG)
                            touches++
                        }
                        assertEquals(
                            listOf("Choose a low lamp"),
                            readAloud().filter { "Choose" in it || "finger" in it },
                        )
                        for (lamp in readAloud().filter { it.startsWith("Low lamp") }) {
                            touch(lamp)
                            if (NUMBER in spoken()) break
                            assertEquals("$lamp. In this light the paper is smooth.", spoken())
                        }
                        assertTrue(NUMBER in readAloud())
                        touch(NUMBER)
                        touch("Use this place")
                    }
                    assertEquals(listOf<Target>(Target.Hotspot(AssetId("pad"), "number")), sent)
                    touches
                }
            assertEquals(mapOf(PaperLight.LEFT to 3, PaperLight.TOP to 4, PaperLight.RIGHT to 5), cost, "$tier")
        }
    }

    private fun play(
        tier: DeviceTier = DeviceTier.STANDARD,
        still: Boolean = true,
        tilt: HandTilt? = phone,
        desk: PaperDesk = PaperSample.desk(PaperSample.pressed),
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            view = LocalView.current
            StudioTheme(dark = false, reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalDeviceTier provides tier,
                    LocalHandTilt provides tilt,
                    LocalLifecycleOwner provides owner,
                ) { desk.paperTool() }
            }
        },
        game,
    )

    private fun SpokenScreen.drag(
        from: Offset,
        way: Offset,
    ) {
        with(PaperHand(view)) {
            down(listOf(from))
            move(listOf(from + way))
            up()
        }
        advance(LONG)
    }

    private fun SpokenScreen.stop() =
        nodes()
            .single {
                it.config.getOrNull(
                    SemanticsProperties.Selected,
                ) == true && "amp" in it.description
            }.description

    private fun SpokenScreen.places() =
        nodes().filter { it.clickable && it.description.startsWith("Pressed") }.map { it.description }

    private fun SpokenScreen.spoken() =
        nodes().first { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.description

    private fun reader(on: Boolean) {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(checkNotNull(manager)).setTouchExplorationEnabled(on)
    }

    /** A phone in a hand, without a sensor. */
    private class Phone : HandTilt {
        private var moved: ((Float, Float) -> Unit)? = null
        val followed: Boolean get() = moved != null

        override fun follow(moved: (x: Float, y: Float) -> Unit): AutoCloseable {
            this.moved = moved
            return AutoCloseable { this.moved = null }
        }

        fun tilt(
            x: Float,
            y: Float,
        ) {
            moved?.invoke(x, y)
        }
    }

    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }

        fun goTo(state: Lifecycle.State) {
            lifecycle.currentState = state
        }
    }

    private companion object {
        const val NUMBER = "Pressed into the paper: No 3864"
        const val TIME = "Pressed into the paper: at 18:30"
        const val LONG = 900L
    }
}

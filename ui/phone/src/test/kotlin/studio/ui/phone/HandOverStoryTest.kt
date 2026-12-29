package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.get
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.NoticeControls
import studio.ui.phone.notify.PlaybackNotices
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The whole phone goes through a change, twenty minutes after midnight, back to the evening before. Numbers are samples. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class HandOverStoryTest {
    private val late = StoryInstant(MIDNIGHT + 20)
    private val early = StoryInstant(MIDNIGHT - 5)
    private val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "second", "holder" to sender.value))
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Ten"), late),
            Op.Say(sender, Body.Text("I will be there"), late),
            Op.Sys(turn, early),
            Op.Enter(group),
            Op.Say(sender, Body.Text(WAITED), StoryInstant(MIDNIGHT - 15)),
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Nine"), early),
        )
    private val away = PhoneTurns.Away(PhoneId("second"), 4, 5)
    private val program = NoticeProgram(ops, follow = true, opening = late)
    private val cues = mutableListOf<String>()

    @Test
    fun theOtherPhoneComesUpLockedAtItsOwnHourWithOneClick() =
        handedOver { time, view ->
            view.settleShell(WHOLE_FRAMES)
            assertEquals(listOf(NEW), view.locks())
            assertContains(view.shellText(), early.date.format())
            assertEquals(1, cues.count { it == "ui.lock" })
            assertTrue(time.director.state.value.director.locked)
            view.press { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Unlock" }
            time.advance(1)
            assertFalse(time.director.state.value.director.locked)
        }

    @Test
    fun whatCameMeanwhileWaitsOnTheLockAndOpensIt() =
        handedOver { time, view ->
            val state = time.director.state.value
            val lock = PlaybackNotices(program.title, state.playback).advance(state, NoticeControls(state.playback), 0)
            val opening = assertNotNull(lock.opening)
            assertEquals(early, opening.firstMinute)
            assertEquals(listOf(1), opening.rows.map { it.count })
            view.settleShell(WHOLE_FRAMES)
            view.press { node -> SemanticsActions.OnClick in node.config && node.says(WAITED) }
            time.advance(1)
            assertFalse(time.director.state.value.director.locked)
        }

    @Test
    fun noFrameShowsTheOtherPhoneBeforeItIsRaised() =
        handedOver { _, view ->
            val dark =
                (1..HELD_FRAME).mapNotNull { frame ->
                    view.settleShell(1)
                    assertEquals(emptyList(), view.news(), "Frame $frame")
                    if (frame < RAISE_FRAME) view.picture() else null
                }
            view.settleShell()
            assertEquals(2, view.news().size)
            val lock = view.picture()
            dark.forEachIndexed { frame, picture -> assertUnlike(lock, picture, "Frame $frame") }
            // The old hour stands still in the dark, then its figures run, and then the new one stands.
            val (old, turning, new) = listOf(OLD_HOUR, TURN_FRAME, dark.lastIndex).map { dark[it].toList() }
            assertEquals(old, turning)
            assertNotEquals(turning, new)
        }

    /** The lock, the hour and the hand have listeners of their own. Each in turn hears of the change a frame late. */
    @Test
    fun noListenerThatIsLateLetsTheOtherPhoneShine() {
        var late = 0
        do {
            val listeners = LateListener(late)
            handedOver(listeners) { _, view ->
                repeat(LATE_FRAMES) { frame ->
                    view.settleShell(1)
                    listeners.release()
                    assertEquals(emptyList(), view.news(), "Listener $late of ${listeners.heard}, frame $frame")
                }
            }
        } while (++late < listeners.heard)
        assertTrue(late > FEWEST_LISTENERS, "$late listeners")
    }

    /** Hardly a point of the bright lock screen may be seen already. Black points say nothing. */
    private fun assertUnlike(
        lock: IntArray,
        picture: IntArray,
        frame: String,
    ) {
        val lit = lock.indices.filter { lock[it] != Color.BLACK }
        assertTrue(lit.size > lock.size / 2, "The lock screen is dark")
        assertTrue(lit.count { picture[it] == lock[it] } < lit.size / 100, frame)
    }

    private fun ComposeView.picture(): IntArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        val points = IntArray(width * height / SPARSE) { bitmap[it * SPARSE % width, it * SPARSE / width] }
        bitmap.recycle()
        return points
    }

    private fun handedOver(
        listeners: LateListener = LateListener(null),
        check: (VirtualDirector<TitleSession, *>, ComposeView) -> Unit,
    ) {
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("first"), sender, listOf(away)))
        val devices = PhonesTable(listOf("first", "second").map { Device(PhoneId(it), sender, emptyList()) })
        val title = program.title.copy(tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(devices)))
        program.session(program.episode.withTables(mapOf(PhoneTurns.TABLE.name to turns))).use { time ->
            time.advanceUntilIdle()
            time.director.intent(
                Intent.Unlock(
                    time.director.state.value.director.notices
                        .single(),
                ),
            )
            time.advance(1)
            assertFalse(time.director.state.value.director.locked)
            withShellActivity({ mounted(time, title) }, effects = listeners) { _, view ->
                time.director.intent(Intent.Focus(chat))
                listeners.arm()
                time.advanceUntilIdle()
                // Whoever is not late has heard of it and said so before the first frame.
                shadowOf(Looper.getMainLooper()).idle()
                Snapshot.sendApplyNotifications()
                check(time, view)
            }
        }
    }

    @Composable
    private fun mounted(
        time: VirtualDirector<TitleSession, *>,
        title: TitlePack,
    ) {
        val phone =
            remember {
                PhoneInstallation(
                    time.director,
                    title,
                    Plugins(emptyList(), listOf(Card)),
                    time.clock,
                ) { Handle }
            }
        StudioTheme { StoryPhone(phone, { null }, { cues += it }, {}) }
    }

    private fun ComposeView.locks() =
        shellNodes()
            .filter { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Unlock" }
            .map { it.config[SemanticsProperties.Text].single().text }

    /** The hour and the message that only the new phone has. */
    private fun ComposeView.news() = shellNodes().filter { it.says(NEW) || it.says(WAITED) }.map { it.id }

    private fun ComposeView.press(which: (SemanticsNode) -> Boolean) {
        val click = shellNodes().single(which).config[SemanticsActions.OnClick]
        assertTrue(click.action?.invoke() == true)
    }

    private fun SemanticsNode.says(words: String): Boolean {
        val spoken = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        val shown = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        return (spoken + shown).any { words in it }
    }

    private object Handle : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val WAITED = "Are you there"
        const val NEW = "23:55"
        const val MIDNIGHT = 28_800_000L
        const val WHOLE_FRAMES = 160
        const val SPARSE = 7

        // Of 16 ms each. The hour alone stands from 940 ms on, its figures run from 1020 ms on and the page rises at 1500 ms.
        const val OLD_HOUR = 60
        const val TURN_FRAME = 63
        const val RAISE_FRAME = 93
        const val HELD_FRAME = 150
        const val LATE_FRAMES = 5
        const val FEWEST_LISTENERS = 3
    }
}

/** The main thread as a phone has it: what the engine tells reaches the listeners one by one, and a frame may lie between. Counts from 0. */
@Suppress("MagicNumber")
private class LateListener(
    private val late: Int?,
) : CoroutineDispatcher() {
    private val main = Dispatchers.Main.immediate
    private var armed = false
    private var held: (() -> Unit)? = null
    var heard = 0
        private set

    override fun isDispatchNeeded(context: CoroutineContext) = armed || main.isDispatchNeeded(context)

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        if (armed && heard++ == late) held = { main.dispatch(context, block) } else main.dispatch(context, block)
    }

    fun arm() {
        armed = true
    }

    fun release() {
        armed = false
        held?.invoke()
        held = null
    }
}

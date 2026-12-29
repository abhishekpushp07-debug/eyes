package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.live.*
import studio.apps.recorder.live.StopControl.Hand
import studio.apps.recorder.play.RecordingView
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderState
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.ui.phone.shell.RecordingBar
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.SpeakingState

/** Prepare inputs for a future capture host. No pixels or golden comparisons run here. */
class RecorderShotsTest {
    private enum class Scene { LIST, EARLY, MID_LINE, WAITING, OPTIONS, FINISHED, CONVERSATION_BAR }
    private enum class Theme { LIGHT, DARK }
    private data class Input(val scene: Scene, val theme: Theme, val device: String, val fontScale: Float)
    private val thread = ThreadId("sample")
    private val peer = ContactId("peer")
    private val rows = listOf(RecordingRow(0, peer, "red", false), RecordingRow(500, null, "blue", true),
        RecordingRow(1000, peer, "round", false))
    private val state = RecorderState.Live(thread, "Room", 1000, null)

    @Test fun fourteenCaptureInputsAtLargeType() {
        val inputs = Theme.entries.flatMap { theme -> Scene.entries.map { Input(it, theme, "PhoneSmall", 1.3f) } }
        assertEquals(14, inputs.distinct().size)
        for (input in inputs) {
            assertEquals("PhoneSmall", input.device)
            assertEquals(1.3f, input.fontScale)
            when (input.scene) {
                Scene.LIST -> {
                    val title = RecorderPlugin.Title("Recorder", "icon", "Empty")
                    val visit = RecorderPlugin.Visit(title, state, emptyList(), "Day")
                    val plugin = assertNotNull(RecorderPlugin.forTitle(title, { visit }) { _, _ -> error("capture") })
                    assertTrue(assertNotNull(plugin.home()).rows.single().isLive)
                }
                Scene.EARLY, Scene.MID_LINE, Scene.WAITING, Scene.OPTIONS -> liveInput(input.scene)
                Scene.FINISHED -> {
                    val entries = rows.mapIndexed { i, row ->
                        RecordingView.Entry(row, RecordingView.MessageTarget(thread, "line$i"))
                    }
                    val view = RecordingView(entries, 1500, { null }, { error("capture") })
                    view.scrubber.seek(750)
                    assertSame(entries[1], view.highlighted)
                    assertNotNull(view.audioNote)
                    view.close()
                }
                Scene.CONVERSATION_BAR -> {
                    val visit = RecordingBar.Visit(state, RecordingBar.Surface.OTHER)
                    val bar = RecordingBar({ visit }) { error("capture") }
                    assertEquals("Room", assertNotNull(bar.indicator(visit)?.strip).place)
                }
            }
        }
    }

    private fun liveInput(scene: Scene) {
        val visible = if (scene == Scene.EARLY) emptyList() else rows
        val hand = if (scene == Scene.WAITING) Hand.AWAITING_RECORDER_STOP else Hand.INERT
        val preview = if (scene == Scene.MID_LINE) SpeakingState(peer, "red blue", false, 800) { 400 } else null
        val current = state.copy(elapsedMs = visible.lastOrNull()?.offsetMs ?: 0, speaking = preview?.contact)
        lateinit var frame: LiveRecording.Frame
        val live = LiveRecording(thread, { frame }) { error("capture") }
        frame = live.Frame(current, visible, hand, 0)
        assertEquals(scene == Scene.WAITING, live.stop.enabled(frame))
        val captions = CaptionLayout(visible, preview, { if (it == null) "Me" else "Guide" }, "Notice")
        if (scene == Scene.MID_LINE) assertEquals(3, captions.drawLast(false) { _, _, _ -> })
        if (scene == Scene.EARLY) assertTrue(captions.lines.isEmpty())
        if (scene == Scene.OPTIONS) {
            val options = listOf(SpokenChoice.Option("a", "red"), SpokenChoice.Option("b", "blue"))
            lateinit var prompt: SpokenChoice
            prompt = SpokenChoice(live, options, { prompt }) { _, _ -> error("capture") }
            assertEquals(3, captions.lines.size)
            assertEquals(listOf("red", "blue"), prompt.rows(frame))
        }
    }
}

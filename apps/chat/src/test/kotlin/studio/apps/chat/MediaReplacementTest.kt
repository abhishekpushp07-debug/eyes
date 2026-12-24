package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.RideRows
import studio.apps.chat.media.RideStatus
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
import studio.apps.chat.media.rideCardView
import studio.apps.chat.media.voiceBubbleView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Matching message positions across replays and fixed voice durations.
class MediaReplacementTest {
    @Test
    fun aReplayedRideNeverCrossfadesWithThePreviousRide() {
        fun ride(text: String) = checkNotNull(RideRows { _, _ -> }.share("A", RideStatus(1L, "10.00", text)))
        val current = mutableStateOf(ride("Arrived"))
        withConversation(content = {
            rideCardView("Sender", current.value)
        }) { view ->
            assertTrue("Arrived" in view.mediaLabels())
            current.value = ride("Waiting")
            view.settleChat(3)
            for (merged in listOf(false, true)) {
                assertTrue("Waiting" in view.mediaLabels(merged))
                assertFalse("Arrived" in view.mediaLabels(merged))
            }
        }
    }

    @Test
    fun retainedVoiceActionsCannotControlAReplacementInTheSameSlot() {
        val positions = mutableListOf<Long>()
        val rates = mutableListOf<VoiceRate>()
        val note = VoiceNote(false, true, VoiceRate.NORMAL, List(40) { 0.5f })

        fun clip() = VoicePlayhead(20_000L, { 0L }, positions::add)
        val current = mutableStateOf(clip())
        withConversation(content = {
            voiceBubbleView(note, current.value, VoiceControls({}, rates::add)) {}
        }) { view ->
            fun speed() =
                view.mediaNodes().firstNotNullOf { node ->
                    val text =
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            ?.singleOrNull()
                            ?.text
                    node.config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action
                        ?.takeIf { text == VoiceRate.NORMAL.label }
                }

            fun seek() = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
            val oldSpeed = speed()
            val oldSeek = seek()
            current.value = clip()
            view.layoutChat()
            val speedAccepted = oldSpeed()
            val seekAccepted = oldSeek(0.75f)
            assertEquals(listOf(false, false), listOf(speedAccepted, seekAccepted))
            assertTrue(positions.isEmpty() && rates.isEmpty())
            assertTrue(speed()())
            assertTrue(seek()(0.5f))
            assertEquals(listOf(VoiceRate.QUICK), rates)
            assertEquals(listOf(10_000L), positions)
        }
    }

    @Test
    fun aRetainedSaveCannotPinTheReplacementImage() {
        fun zoom() = ZoomState(IntSize(400, 300), IntSize(360, 640))
        val current = mutableStateOf(zoom())
        val saved = mutableListOf<ZoomState>()
        withConversation(content = {
            val state = current.value
            val details = ViewerDetails("Sender", "12.30", "Details")
            photoViewer(state, details, ViewerActions({}, { saved.add(state) })) {}
        }) { view ->
            fun save() =
                view.mediaNodes(merged = true).firstNotNullOf { node ->
                    val text =
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            ?.singleOrNull()
                            ?.text
                    node.config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action
                        ?.takeIf { text == "Save as evidence" }
                }
            val prior = save()
            current.value = zoom()
            view.layoutChat()
            assertFalse(prior())
            assertTrue(saved.isEmpty())
            assertTrue(save()())
            assertEquals(listOf(current.value), saved)
        }
    }
}

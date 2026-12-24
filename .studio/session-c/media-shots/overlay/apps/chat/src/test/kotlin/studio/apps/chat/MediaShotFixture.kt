package studio.apps.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.VoiceWaveform
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.transcriptView
import studio.apps.chat.media.voiceBubbleView
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

private const val DIRECTORY = "../../titles/_fixtures/mini/assets/img/e1/"

internal fun cardShot(
    name: String,
    config: ShotConfig = ShotConfig.PhoneTall,
    outgoing: Boolean = false,
    content: @Composable () -> Unit,
) {
    Shot.capture(name, config) {
        val paper = if (config.dark) Color(0xff101920) else Color(0xffdae2e4)
        val align = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart
        mediaTheme(if (config.dark) MediaTokens.dark else MediaTokens.light) {
            Box(Modifier.fillMaxSize().background(paper).padding(MediaTokens.inset), contentAlignment = align) {
                content()
            }
        }
    }
}

@Suppress("MagicNumber")
@Composable
internal fun cornerImage(
    alternate: Boolean = false,
    modifier: Modifier = Modifier.fillMaxSize(),
    scale: ContentScale = ContentScale.Crop,
) {
    val data =
        remember(alternate) {
            val asset = if (alternate) "corners-44.webp" else "corners-52.webp"
            checkNotNull(BitmapFactory.decodeFile(DIRECTORY + asset)).asImageBitmap()
        }
    Image(data, "Corner marks", modifier, contentScale = scale)
}

@Suppress("MagicNumber")
@Composable
internal fun samplePhoto(
    portrait: Boolean = false,
    forwarded: Boolean = false,
    loading: Boolean = false,
    outgoing: Boolean = false,
    placeholder: Boolean = false,
) {
    val size = if (portrait) DpSize(180.dp, 240.dp) else DpSize(240.dp, 180.dp)
    val caption = if (outgoing) "Corner marks" else null
    val bubble = PhotoBubble("13.05", outgoing, caption, forwarded, "✓✓")
    photoBubbleView(bubble, size, PhotoActions({}, {})) {
        if (placeholder) artPlaceholderView(ArtPlaceholder("sample", 4, 3, "Sender", "13.05"), true)
        if (!loading && !placeholder) {
            val frame = if (portrait) Modifier.requiredSize(240.dp, 180.dp).rotate(90f) else Modifier.fillMaxSize()
            cornerImage(modifier = frame)
        }
    }
}

@Suppress("MagicNumber")
@Composable
internal fun sampleVoice(
    playing: Boolean,
    expanded: Boolean,
    placeholder: Boolean,
) {
    val bars = VoiceWaveform.bars("tone", 1000L, null)
    val note = VoiceNote(playing, !placeholder, VoiceRate.NORMAL, bars)
    val head = VoicePlayhead(1000L, { if (playing) 400L else 0L }) {}
    voiceBubbleView(note, head, VoiceControls({}, {}), Modifier.fillMaxWidth()) {
        transcriptView(Transcript("“This sample has a transcript.”"), expanded || placeholder)
    }
}

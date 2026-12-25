package studio.apps.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.apps.chat.list.Receipt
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
import studio.script.model.ir.Body
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

private const val DIRECTORY = "/media/"
private const val CORNERS = "Corner marks"
private const val SAMPLE = "“This sample has a transcript.”"

internal fun cardShot(
    name: String,
    config: ShotConfig = ShotConfig.PhoneTall,
    outgoing: Boolean = false,
    content: @Composable () -> Unit,
) {
    Shot.capture(name, config) {
        StudioTheme(dark = config.dark, reduceMotion = true) {
            val paper = Studio.colors.surface0
            val align = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart
            mediaTheme {
                Box(Modifier.fillMaxSize().background(paper).padding(MediaTokens.inset), contentAlignment = align) {
                    content()
                }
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
            checkNotNull(MediaTokens::class.java.getResourceAsStream(DIRECTORY + asset)).use {
                checkNotNull(BitmapFactory.decodeStream(it)).asImageBitmap()
            }
        }
    Image(data, CORNERS, modifier, contentScale = scale)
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
    val caption = if (outgoing) CORNERS else null
    val bubble = PhotoBubble("13.05", outgoing, caption, forwarded, Receipt.READ)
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
    episode: Body.Media? = null,
) {
    val duration = (episode?.seconds ?: 1) * 1000L
    val bars = VoiceWaveform.bars("tone", duration, null)
    val note = VoiceNote(playing, !placeholder, VoiceRate.NORMAL, bars)
    val head = VoicePlayhead(duration, { if (playing) 400L else 0L }) {}
    voiceBubbleView(note, head, VoiceControls({}, {}), Modifier.fillMaxWidth()) {
        transcriptView(Transcript(if (episode == null) SAMPLE else episode.transcript), expanded || placeholder)
    }
}

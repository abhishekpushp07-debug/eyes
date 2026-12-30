package studio.apps.calls

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.CallRole
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass
import studio.ui.phone.shell.PageBackHandler

private const val DEAF_MS = 400L
private const val ICON = 20
private const val FULL = 1f

/** Somebody calls. The picture breathes with the rounds of the ring. Back makes the room small and refuses nothing. */
@Composable
internal fun incomingCall(
    ring: Ring,
    hand: RingHand,
    look: CallLook,
    leave: () -> Unit,
) {
    val face by hand.face.collectAsState()
    val breath = rememberBreath(look.rounds, alive = face.taken == null)
    LaunchedEffect(hand) {
        delay(DEAF_MS)
        hand.wake()
    }
    PageBackHandler(leave)
    val message = Studio.lexicon.text(P64Words.MESSAGE)
    val lines = face.lines
    val sheet = remember(hand, lines, message) { if (lines.isEmpty()) null else messageSheet(message, lines, hand) }
    val kind = Studio.lexicon.text(if (ring.video) P64Words.VIDEO else P64Words.VOICE)
    lightsDown {
        OverlayHost(sheet, hand::close) {
            callRoom(
                CallHeading(ring.caller.contact.name, kind, leave),
                look.film,
                picture = { if (look.film == null) callerPicture(ring.caller, look.images, breath) },
                signs = { FuseLine(ring.time.runs, Modifier.padding(horizontal = Studio.dimens.space24)) },
            ) {
                ringRail(hand, face, breath, Modifier.weight(FULL, fill = false))
                messageButton(message, hand, face)
                LetItPass(ring.time.waits, hand::letPass, Modifier.padding(horizontal = Studio.dimens.space24))
            }
        }
    }
}

@Composable
private fun messageButton(
    label: String,
    hand: RingHand,
    face: RingHand.Face,
) {
    val space = Studio.dimens
    val quiet = Studio.colors.onSurfaceMedium
    Pressable(
        { hand.press(CallRole.Message) },
        Modifier.padding(top = space.space8).refusal(
            face.refused?.takeIf {
                it.role ==
                    CallRole.Message
            },
        ),
    ) {
        Row(
            Modifier.padding(horizontal = space.space16),
            Arrangement.spacedBy(space.space8),
            Alignment.CenterVertically,
        ) {
            Icon(Icons.ChatBubble, null, Modifier.size(ICON.dp), quiet)
            Text(label, style = Studio.type.label, color = quiet)
        }
    }
}

/** The lines the writer wrote, and nothing else. */
private fun messageSheet(
    label: String,
    lines: List<RingAct>,
    hand: RingHand,
) = BottomSheet(label) {
    val space = Studio.dimens
    Column(
        Modifier.padding(space.space16),
        Arrangement.spacedBy(space.space8),
    ) {
        val edge = Modifier.border(space.outline, Studio.colors.outline, Studio.shapes.card)
        for (line in lines) line.option?.let { option -> OptionChip(option.label, { hand.say(line) }, edge) }
    }
}

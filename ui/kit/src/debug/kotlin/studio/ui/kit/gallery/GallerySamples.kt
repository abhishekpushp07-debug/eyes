package studio.ui.kit.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.Badge
import studio.ui.kit.components.Banner
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.Overlay
import studio.ui.kit.components.OverlayLayer
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Surface
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.Text
import studio.ui.kit.components.Toast
import studio.ui.kit.effects.glass
import studio.ui.kit.icons.Icons

/** The debug activity and the screenshot matrix consume these same, self-contained samples. */
public enum class GallerySample(
    public val title: String,
    public val heightDp: Int,
    internal val content: @Composable () -> Unit,
) {
    CHAT("Conversation", CHAT_HEIGHT, { Conversation() }),
    BUTTONS("Buttons", BUTTON_HEIGHT, { Buttons() }),
    CHOICES("Replies", CHOICES_HEIGHT, { Replies() }),
    CONTACTS("Avatars", SMALL, { Contacts() }),
    NOTICES("Notifications", NOTICES_HEIGHT, { Notices() }),
    SHEET("Bottom sheet", OVERLAY_HEIGHT, { OverlaySample(true) }),
    DIALOG("Dialog", OVERLAY_HEIGHT, { OverlaySample(false) }),
    LAYOUT("List and spacing", LAYOUT_HEIGHT, { Layout() }),
    ICONS("Icons", ICON_HEIGHT, { Symbols() }),
    COLOURS("Colours", COLOUR_HEIGHT, { Palette() }),
    TYPE("Type", TYPE_HEIGHT, { TypeScale() }),
    MOTION("Motion", MOTION_HEIGHT, { MotionPreview() }),
    HAPTICS("Haptics", HAPTICS_HEIGHT, { TouchPreview() }),
    SOUNDS("Sound cues", SOUNDS_HEIGHT, { SoundPreview() }),
}

@Composable
public fun GallerySamples(sample: GallerySample) {
    Column(
        Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        sample.content()
    }
}

private val sender = Contact(ContactId("gallery-sender"), "Asha")
private val caller = Contact(ContactId("gallery-caller"), "Unknown", kind = ContactKind.UNKNOWN_NUMBER)

@Composable
private fun Conversation() {
    var calling by remember { mutableStateOf(false) }
    val colors = Studio.colors
    val size = Studio.dimens
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size.space12)) {
        Avatar(sender, AVATAR.dp)
        Column(Modifier.weight(FULL)) {
            Text(sender.name, style = Studio.type.header)
            val status = if (calling) "Calling…" else Studio.lexicon.text(LexKeys.CHAT_ONLINE)
            Text(status, style = Studio.type.meta, color = colors.onSurfaceMedium)
        }
        Pressable({ calling = !calling }, description = if (calling) "End call" else "Call") {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Phone, null, tint = if (calling) colors.danger else colors.accent)
            }
        }
    }
    Pill("Today")
    Text(
        "Is the train on time?",
        Modifier.background(colors.bubbleIn, Studio.shapes.bubble).padding(size.space12),
        color = colors.onBubbleIn,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(
            "Yes, I’m at the station.",
            Modifier.background(colors.bubbleOut, Studio.shapes.bubble).padding(size.space12),
            color = colors.onBubbleOut,
        )
    }
}

@Composable
private fun Buttons() {
    var saved by remember { mutableStateOf(false) }
    PrimaryButton(if (saved) "Saved" else "Save changes", { saved = true }, Modifier.fillMaxWidth(), !saved)
    SecondaryButton("Edit details", { saved = false }, Modifier.fillMaxWidth())
    QuietButton("Cancel", { saved = false }, Modifier.fillMaxWidth())
}

@Composable
private fun Replies() {
    var tried by remember { mutableStateOf(false) }
    OptionChip("I can meet you there.", { tried = true }, tried = tried, mark = "A")
    OptionChip("Which exit should I take to get to the bus stop?", { tried = false }, mark = "B")
    OptionChip("I already checked the route.", {}, tried = true, mark = "C")
}

@Composable
private fun Contacts() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(sender, Studio.dimens.space32)
        Avatar(sender, AVATAR.dp)
        GroupAvatar(LARGE_AVATAR.dp)
        Avatar(caller, AVATAR.dp)
    }
}

@Composable
private fun Notices() {
    var count by remember { mutableStateOf(START_COUNT) }
    Banner({ Avatar(sender, AVATAR.dp) }, sender.name, "Meet me at the gate.", "Messages")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        QuietButton("Add notice", { count++ })
        Badge(count)
        Badge(MANY)
    }
    Pill("Reminder set", Icons.Bell)
    Toast("Changes saved")
}

@Composable
private fun OverlaySample(sheet: Boolean) {
    var visible by remember(sheet) { mutableStateOf(true) }
    val close = { visible = false }
    BackHandler(enabled = visible, onBack = close)
    val sample: Overlay =
        if (sheet) {
            BottomSheet("Share using") {
                SecondaryButton("Messages", close)
                QuietButton("Cancel", close)
            }
        } else {
            SystemDialog(
                "Discard draft?",
                "This draft will be deleted.",
                DialogAction("Discard", close),
                DialogAction("Cancel", close),
            )
        }
    Box(Modifier.fillMaxWidth().height(PANEL.dp), contentAlignment = Alignment.Center) {
        if (visible) {
            OverlayLayer(sample, { OPEN }, Modifier, close)
        } else {
            PrimaryButton("Show again", { visible = true })
        }
    }
}

@Composable
private fun Layout() {
    val size = Studio.dimens
    val gaps = listOf(size.space2, size.space4, size.space8, size.space12, size.space16, size.space24, size.space32)
    Text("Spacing in dp", Modifier.glass(RAISED).padding(size.space8), style = Studio.type.label)
    StudioLazyColumn(gaps.size, { gaps[it].toString() }, { "spacing" }, Modifier.height(LIST.dp)) { index ->
        val gap = gaps[index]
        Surface(index % TIERS, Modifier.fillMaxWidth(), Studio.shapes.card) {
            Row(
                Modifier.padding(size.space8),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Grid, null, tint = Studio.colors.accent)
                Text(gap.value.toInt().toString())
            }
        }
    }
    Text("Touch ${size.minTouchTarget} · Content up to ${size.maxContentWidth}", style = Studio.type.meta)
}

private const val CHAT_HEIGHT = 352
private const val BUTTON_HEIGHT = 224
private const val CHOICES_HEIGHT = 384
private const val SMALL = 88
private const val NOTICES_HEIGHT = 360
private const val OVERLAY_HEIGHT = 368
private const val LAYOUT_HEIGHT = 512
private const val ICON_HEIGHT = 376
private const val COLOUR_HEIGHT = 552
private const val TYPE_HEIGHT = 452
private const val MOTION_HEIGHT = 572
private const val HAPTICS_HEIGHT = 406
private const val SOUNDS_HEIGHT = 336
private const val AVATAR = 40
private const val LARGE_AVATAR = 56
private const val START_COUNT = 8
private const val MANY = 120
private const val RAISED = 1
private const val TIERS = 4
private const val LIST = 362
private const val PANEL = 336
private const val FULL = 1f
private const val OPEN = 0f

package studio.apps.chat.live

import androidx.compose.runtime.Stable
import studio.kernel.AssetId
import studio.script.model.PhoneProfile

internal enum class ChatEvent { SEND, RECEIVE, PIN, CHOOSE, SWIPE, SELECT }

internal data class ChatCue(
    val sound: String?,
    val touch: String?,
)

private val defaults =
    mapOf(
        ChatEvent.SEND to ChatCue("ui.send", "confirm"),
        ChatEvent.RECEIVE to ChatCue("ui.receive", null),
        ChatEvent.PIN to ChatCue("ui.pin", "confirm"),
        ChatEvent.CHOOSE to ChatCue(null, "tick"),
        ChatEvent.SWIPE to ChatCue(null, "tick"),
        ChatEvent.SELECT to ChatCue(null, "tick"),
    )

@Stable
internal class ChatCues(
    private val profile: PhoneProfile,
    overrides: Map<ChatEvent, ChatCue>,
    private val sound: (AssetId?, String) -> Unit,
    private val haptic: (AssetId?, String) -> Unit,
) {
    private val cues = defaults + overrides

    fun request(
        event: ChatEvent,
        binding: ChatCue? = null,
    ) {
        val cue = binding ?: cues.getValue(event)
        cue.sound?.let { sound(profile.soundSet, it) }
        cue.touch?.let { haptic(profile.hapticSet, it) }
    }
}

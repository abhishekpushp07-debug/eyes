package studio.ui.phone.notify

import androidx.compose.runtime.Stable

internal enum class NoticeKind {
    DIRECT,
    GROUP,
    REMINDER,
    MISSED_CALL,
    DIALING,
    CALL_ENDED,
    APP,
    REMOVAL,
    BURST,
}

internal enum class Situation { FOCUSED, ELSEWHERE, LOCKED }

internal enum class NoticeSound { TICK, NOTIFY, GROUP, CHIME, MISSED, DIAL, END, APP, THUD }

internal enum class NoticeHaptic { SOFT, LONG_SOFT, PAIR, KNOCK, THUD }

internal enum class Ringer { NORMAL, VIBRATE, SILENT }

internal data class NotifyCue(
    val sound: NoticeSound?,
    val haptic: NoticeHaptic?,
)

internal data class CueKey(
    val kind: NoticeKind,
    val situation: Situation,
)

/** A fixed snapshot for one installation. The device's ringer policy always applies last. */
@Stable
internal class NotifyCues(
    overrides: Map<CueKey, NotifyCue> = emptyMap(),
    directed: Map<CueKey, DirectedOverride> = emptyMap(),
) {
    private val custom = overrides.toMap()
    private val edits = directed.toMap()

    fun overrideFor(key: CueKey): DirectedOverride? = edits[key]

    fun resolve(
        kind: NoticeKind,
        situation: Situation,
        ringer: Ringer,
    ): NotifyCue {
        val cue = custom[CueKey(kind, situation)] ?: defaults(kind, situation)
        return when (ringer) {
            Ringer.NORMAL -> cue
            Ringer.VIBRATE -> cue.copy(sound = null)
            Ringer.SILENT -> NotifyCue(null, null)
        }
    }

    private fun defaults(
        kind: NoticeKind,
        situation: Situation,
    ): NotifyCue =
        when (kind) {
            NoticeKind.DIRECT -> message(NoticeSound.NOTIFY, situation)
            NoticeKind.GROUP -> message(NoticeSound.GROUP, situation)
            NoticeKind.REMINDER -> NotifyCue(NoticeSound.CHIME, NoticeHaptic.PAIR)
            NoticeKind.MISSED_CALL -> NotifyCue(NoticeSound.MISSED, NoticeHaptic.KNOCK)
            NoticeKind.DIALING -> NotifyCue(NoticeSound.DIAL, null)
            NoticeKind.CALL_ENDED -> NotifyCue(NoticeSound.END, NoticeHaptic.SOFT)
            NoticeKind.APP -> message(NoticeSound.APP, situation)
            NoticeKind.REMOVAL -> NotifyCue(NoticeSound.THUD, NoticeHaptic.THUD)
            NoticeKind.BURST -> NotifyCue(NoticeSound.TICK, null)
        }

    private fun message(
        tone: NoticeSound,
        situation: Situation,
    ): NotifyCue =
        when (situation) {
            Situation.FOCUSED -> NotifyCue(NoticeSound.TICK, null)
            Situation.ELSEWHERE -> NotifyCue(tone, NoticeHaptic.SOFT)
            Situation.LOCKED -> NotifyCue(tone, NoticeHaptic.LONG_SOFT)
        }
}

/** Read only named arrival cells from the same verified profile sets used by the phone shell. */
internal fun notificationOverrides(
    sounds: Map<String, String>,
    touches: Map<String, String>,
): NotifyCues {
    val defaults = NotifyCues()
    if (sounds.isEmpty() && touches.isEmpty()) return defaults
    val changes = mutableMapOf<CueKey, NotifyCue>()
    val edits = mutableMapOf<CueKey, DirectedOverride>()
    for (kind in NoticeKind.entries) {
        for (place in Situation.entries) {
            val name = "notice.${kind.name.lowercase()}.${place.name.lowercase()}"
            if (name !in sounds && name !in touches) continue
            val edit = validated(sounds[name], touches[name]) ?: continue
            val key = CueKey(kind, place)
            val base = defaults.resolve(kind, place, Ringer.NORMAL)
            changes[key] = base.withOverrides(edit.sound, edit.touch)
            edits[key] = edit
        }
    }
    return NotifyCues(changes, edits)
}

private fun validated(
    tone: String?,
    touch: String?,
): DirectedOverride? {
    val sound = tone?.takeIf { it.isEmpty() || NoticeSound.entries.any { sound -> sound.token == tone } }
    val pulse = touch?.takeIf { it.isEmpty() || NoticeHaptic.entries.any { pulse -> pulse.name.lowercase() == touch } }
    return if (sound == null && pulse == null) null else DirectedOverride(sound, pulse)
}

private fun NotifyCue.withOverrides(
    tone: String?,
    touch: String?,
): NotifyCue =
    NotifyCue(
        if (tone == "") null else NoticeSound.entries.find { it.token == tone } ?: sound,
        if (touch == "") null else NoticeHaptic.entries.find { it.name.lowercase() == touch } ?: haptic,
    )

package studio.ui.phone.notify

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

internal class NotifyCues(
    overrides: Map<CueKey, NotifyCue> = emptyMap(),
) {
    private val custom = overrides.toMap()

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

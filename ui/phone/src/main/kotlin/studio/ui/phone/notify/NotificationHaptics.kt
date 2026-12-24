package studio.ui.phone.notify

import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.Prim
import studio.ui.kit.tokens.Primitive
import studio.ui.kit.tokens.Sounds

/** Additional notification patterns. The debug audition and the active phone share these exact values. */
public object NotificationHaptics {
    public val longSoft: HapticSpec =
        HapticSpec(
            listOf(Prim(Primitive.Click, SOFT), Prim(Primitive.Tick, TAIL, AFTER_CLICK)),
            longArrayOf(LONG_MS),
            intArrayOf(LONG_POWER),
        )
    public val pair: HapticSpec =
        HapticSpec(
            listOf(Prim(Primitive.Click, SOFT), Prim(Primitive.Click, SOFT, GAP)),
            longArrayOf(PULSE_MS, GAP.toLong(), PULSE_MS),
            intArrayOf(PULSE_POWER, REST, PULSE_POWER),
        )
    public val knock: HapticSpec =
        HapticSpec(
            listOf(Prim(Primitive.Click, FIRM)),
            longArrayOf(KNOCK_MS),
            intArrayOf(KNOCK_POWER),
        )
}

internal val NoticeHaptic.pattern: HapticSpec
    get() =
        when (this) {
            NoticeHaptic.SOFT -> Haptics.soft
            NoticeHaptic.LONG_SOFT -> NotificationHaptics.longSoft
            NoticeHaptic.PAIR -> NotificationHaptics.pair
            NoticeHaptic.KNOCK -> NotificationHaptics.knock
            NoticeHaptic.THUD -> Haptics.thud
        }

internal val NoticeSound.token: String
    get() =
        when (this) {
            NoticeSound.TICK -> Sounds.receive
            NoticeSound.NOTIFY -> Sounds.notify
            NoticeSound.GROUP -> Sounds.receiveOther
            NoticeSound.CHIME -> Sounds.reminder
            NoticeSound.MISSED, NoticeSound.DIAL, NoticeSound.END -> Sounds.call
            NoticeSound.APP -> Sounds.notify
            NoticeSound.THUD -> Sounds.removed
        }

private const val SOFT = 0.30f
private const val TAIL = 0.20f
private const val FIRM = 0.55f
private const val AFTER_CLICK = 14
private const val GAP = 68
private const val LONG_MS = 32L
private const val LONG_POWER = 66
private const val PULSE_MS = 18L
private const val PULSE_POWER = 48
private const val REST = 0
private const val KNOCK_MS = 34L
private const val KNOCK_POWER = 110

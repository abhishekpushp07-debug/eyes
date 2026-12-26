package studio.ui.phone

import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Prim
import studio.ui.kit.tokens.Primitive
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.CueKey
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeSound
import studio.ui.phone.notify.NotifyCue
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import studio.ui.phone.notify.notificationOverrides
import studio.ui.phone.notify.pattern
import studio.ui.phone.notify.token
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class NotifyCuesTest {
    @Test
    fun ringerPolicyFollowsEveryCell() {
        val cues = NotifyCues()
        var cells = 0
        for (kind in NoticeKind.entries) {
            for (situation in Situation.entries) {
                val regular = cues.resolve(kind, situation, Ringer.NORMAL)
                assertTrue(assertNotNull(regular.sound).token in Sounds.all)
                regular.haptic?.pattern?.let { pattern ->
                    assertTrue(pattern.primitives.isNotEmpty())
                    assertEquals(pattern.fallbackTimingsMs.size, pattern.fallbackAmplitudes.size)
                }
                assertEquals(regular.copy(sound = null), cues.resolve(kind, situation, Ringer.VIBRATE))
                assertEquals(NotifyCue(null, null), cues.resolve(kind, situation, Ringer.SILENT))
                cells++
            }
        }
        assertEquals(27, cells)
    }

    @Test
    fun everyDocumentedArrivalUsesTheExactSoundAndVibrationForItsLocation() {
        val cues = NotifyCues()
        val conversations =
            mapOf(
                NoticeKind.DIRECT to "ui.notify",
                NoticeKind.GROUP to "ui.receive.other",
                NoticeKind.APP to "ui.notify",
            )
        val independent =
            mapOf(
                NoticeKind.REMINDER to ("ui.reminder" to NoticeHaptic.PAIR),
                NoticeKind.MISSED_CALL to ("ui.call" to NoticeHaptic.KNOCK),
                NoticeKind.DIALING to ("ui.call" to null),
                NoticeKind.CALL_ENDED to ("ui.call" to NoticeHaptic.SOFT),
                NoticeKind.REMOVAL to ("ui.removed" to NoticeHaptic.THUD),
                NoticeKind.BURST to ("ui.receive" to null),
            )
        for (kind in NoticeKind.entries) {
            for (situation in Situation.entries) {
                val expected =
                    independent[kind] ?: when (situation) {
                        Situation.FOCUSED -> "ui.receive" to null
                        Situation.ELSEWHERE -> conversations.getValue(kind) to NoticeHaptic.SOFT
                        Situation.LOCKED -> conversations.getValue(kind) to NoticeHaptic.LONG_SOFT
                    }
                val resolved = cues.resolve(kind, situation, Ringer.NORMAL)
                assertEquals(expected, resolved.sound?.token to resolved.haptic, "$kind $situation")
            }
        }
    }

    @Test
    fun notificationPatternsMatchTheirDocumentedPrimitivesAndFallbacks() {
        val expected =
            mapOf(
                NoticeHaptic.LONG_SOFT to
                    HapticSpec(
                        listOf(Prim(Primitive.Click, 0.30f), Prim(Primitive.Tick, 0.20f, 14)),
                        longArrayOf(32),
                        intArrayOf(66),
                    ),
                NoticeHaptic.PAIR to
                    HapticSpec(
                        listOf(Prim(Primitive.Click, 0.30f), Prim(Primitive.Click, 0.30f, 68)),
                        longArrayOf(18, 68, 18),
                        intArrayOf(48, 0, 48),
                    ),
                NoticeHaptic.KNOCK to
                    HapticSpec(
                        listOf(Prim(Primitive.Click, 0.55f)),
                        longArrayOf(34),
                        intArrayOf(110),
                    ),
            )
        for ((token, spec) in expected) assertEquals(spec, token.pattern, token.name)
    }

    @Test
    fun theLockPatternOutlastsTheSingleSoftPulse() {
        val first = NoticeHaptic.SOFT.pattern
        val locked = NoticeHaptic.LONG_SOFT.pattern
        assertTrue(locked.fallbackTimingsMs.sum() > first.fallbackTimingsMs.sum())
        assertTrue(locked.primitives.size > first.primitives.size)
    }

    @Test
    fun focusedMessagesAndLockedGroupsDiffer() {
        val cues = NotifyCues()
        val focused = cues.resolve(NoticeKind.GROUP, Situation.FOCUSED, Ringer.NORMAL)
        assertEquals(NoticeSound.TICK, focused.sound)
        assertNull(focused.haptic)
        val locked = cues.resolve(NoticeKind.GROUP, Situation.LOCKED, Ringer.NORMAL)
        assertEquals(NotifyCue(NoticeSound.GROUP, NoticeHaptic.LONG_SOFT), locked)
    }

    @Test
    fun titleChangesExactlyOneCellBeforeRingerPolicy() {
        val key = CueKey(NoticeKind.APP, Situation.LOCKED)
        val replacement = NotifyCue(NoticeSound.CHIME, NoticeHaptic.PAIR)
        val title = NotifyCues(mapOf(key to replacement))
        assertEquals(replacement, title.resolve(key.kind, key.situation, Ringer.NORMAL))
        assertNull(title.resolve(key.kind, key.situation, Ringer.VIBRATE).sound)
        assertEquals(NoticeSound.APP, title.resolve(key.kind, Situation.ELSEWHERE, Ringer.NORMAL).sound)
    }

    @Test
    fun profileChangesAreCopiedByChannelAndEmptyMeansSilent() {
        val sounds = mutableMapOf("notice.direct.locked" to Sounds.reminder, "notice.app.focused" to "")
        val touches = mapOf("notice.direct.locked" to "pair", "notice.group.locked" to "unknown")
        val table = notificationOverrides(sounds, touches)
        sounds.clear()
        val selected = NotifyCue(NoticeSound.CHIME, NoticeHaptic.PAIR)
        assertEquals(selected, table.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.NORMAL))
        assertEquals(selected.copy(sound = null), table.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.VIBRATE))
        assertEquals(NotifyCue(null, null), table.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.SILENT))
        assertEquals(NotifyCue(null, null), table.resolve(NoticeKind.APP, Situation.FOCUSED, Ringer.NORMAL))
        val group = NotifyCue(NoticeSound.GROUP, NoticeHaptic.LONG_SOFT)
        assertEquals(group, table.resolve(NoticeKind.GROUP, Situation.LOCKED, Ringer.NORMAL))
        assertEquals(NoticeSound.NOTIFY, table.resolve(NoticeKind.DIRECT, Situation.ELSEWHERE, Ringer.NORMAL).sound)
    }
}

package studio.ui.phone.notify

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.*
import studio.platform.settings.*
import studio.ui.phone.shell.shadeGroups

private fun single(phone: SystemComfort, timeout: (Int?) -> Unit) {
    val a = Arrival(1, "a", "", "1")
    val b = Arrival(2, "b", "", "2")
    val both = NoticeSelection(listOf(a, b), BadgeCounts())
    val one = both.copy(notices = listOf(a))
    val queue = PatientBanners<String>(phone::recommendedTimeoutMs)
    check(queue.advance(one, 0).banner === a && queue.deadlineMs == 10_000L)
    check(queue.advance(one, 9_999).banner === a)
    check(queue.advance(one, 10_000).banner == null)
    val shown = PatientBanners<String>(phone::recommendedTimeoutMs)
    shown.advance(one, 100)
    timeout(null)
    check(shown.advance(both, 1_300).banner === a && shown.deadlineMs == 10_100L)
    val focus = BannerWindow(accessibilityFocus = a.seq)
    check(shown.advance(both, 10_100, focus).banner === a && shown.deadlineMs == null)
    check(shown.advance(both, 10_101, focus, a.seq).banner === a)
    check(shown.advance(both, 10_102, touching = a.seq).banner === a)
    check(shown.advance(both, 10_101).banner === a)
    check(shown.advance(both, 10_103).banner === b && shown.deadlineMs == 14_103L)
    val dismissed = shown.advance(both, 10_104, BannerWindow(dismissed = b.seq))
    check(dismissed.banner == null && dismissed.badges === both.badges)
    val shade = shadeGroups(both.notices, both.focus, { it.seq }, { it.context })
    check(shade.flatten() == listOf(b, a) && dismissed.lockStack.map { it.newest } == listOf(b, a))
    val normal = PatientBanners<String>(phone::recommendedTimeoutMs)
    check(normal.advance(both, 0).banner === a && normal.deadlineMs == 1_200L)
    check(normal.advance(both, 1_200).banner === b)
    check(normal.advance(both, 1_201, BannerWindow(foreground = false), b.seq).banner == null)
    val late = PatientBanners<String>(phone::recommendedTimeoutMs)
    check(late.advance(one, Long.MAX_VALUE).banner === a && late.deadlineMs == null)
}

private fun moveDisplay(scope: CoroutineScope) {
    val first = Arrival(1, "a", "", "1")
    val second = Arrival(2, "b", "", "2")
    val selection = NoticeSelection(listOf(first, second), BadgeCounts())
    val focus = BannerWindow(accessibilityFocus = first.seq)
    val reader = MutableStateFlow(ComfortSnapshot(screenReader = true))
    val original = ComfortPort(scope, reader) { 10_000 }
    var grant: Int? = 12_000
    val replacement = ComfortPort(scope, reader) { grant }
    for (late in listOf(false, true)) {
        grant = 12_000
        val old = PatientBanners<String>(original::recommendedTimeoutMs)
        val shown = old.advance(selection, 100, focus)
        check(shown.banner === first && shown.queue.pending == listOf(second.seq))
        val dismiss = { old.advance(selection, 12_100, BannerWindow(dismissed = first.seq)) }
        check(old.rebind(99, replacement::recommendedTimeoutMs) == null)
        val current = checkNotNull(old.rebind(9_100, replacement::recommendedTimeoutMs))
        grant = null
        check(dismiss() === shown && old.deadlineMs == null && old.rebind(12_100) { it } == null)
        check(current.advance(selection, 9_099, BannerWindow(dismissed = first.seq)) === shown)
        check(current.advance(selection, 10_100).banner === first && current.deadlineMs == null)
        val at = if (late) 12_105L else 12_100L
        if (late) {
            check(current.advance(selection, 12_100, null).banner === first && current.deadlineMs == null)
            check(current.advance(selection, 12_101, focus, first.seq).banner === first)
            check(current.advance(selection, 12_104, BannerWindow(), first.seq).banner === first)
        } else {
            check(current.advance(selection, 12_099, BannerWindow()).banner === first)
            check(current.deadlineMs == at)
        }
        check(current.advance(selection, at, BannerWindow()).banner === second)
        check(current.deadlineMs == at + 4_000)
        val cleared = current.advance(selection, at + 1, BannerWindow(dismissed = second.seq))
        check(cleared.banner == null && cleared.badges === selection.badges)
        val shade = shadeGroups(selection.notices, selection.focus, { it.seq }, { it.context })
        check(shade.flatten() == listOf(second, first) && cleared.lockStack.map { it.newest } == shade.flatten())
    }
}

private fun burst(phone: SystemComfort) {
    val empty = PatientBurst(BannerBurst(emptyList()), phone::recommendedTimeoutMs)
    check(empty.advance(0) == 0L && empty.elapsedMs == 0L && empty.nextAtMs == null)
    val batch = BannerBurst(listOf("1", "2", "3", "4"))
    val clock = PatientBurst(batch, phone::recommendedTimeoutMs)
    check(clock.advance(-1) == -1L)
    check(batch.visible(clock.advance(0)).single().index == 0)
    check(clock.advance(100, touching = true) == 0L && clock.nextAtMs == null)
    check(clock.advance(20_000, focused = true) == 0L)
    check(clock.advance(20_000) == 0L && clock.nextAtMs == 20_350L)
    for (index in 1..3) {
        val previous = clock.elapsedMs
        val at = clock.advance(20_000 + index * 350L)
        check(batch.visible(at).first().index == index && batch.ticks(previous, at) == 1)
    }
    check(clock.nextAtMs == 31_050L && batch.visible(clock.advance(31_049)).size == 3)
    check(batch.visible(clock.advance(31_050, focused = true)).size == 3)
    check(batch.visible(clock.advance(31_051)).isEmpty() && clock.nextAtMs == null)
}

fun main() {
    val file = Files.createTempFile("prefs", ".txt")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val prefs = "schema=2\nclockTiming=Untimed\ntextScale=1.5\n"
        Files.writeString(file, prefs)
        val saved = SettingsV2(file)
        var timeout: Int? = 10_000
        val phone = ComfortPort(scope, MutableStateFlow(ComfortSnapshot())) { timeout }
        single(phone) { timeout = it }
        timeout = 10_000
        burst(phone)
        moveDisplay(scope)
        check(saved.get(ClockTiming) == ClockChoice.Untimed && saved.changes.value == 0L)
        val restored = SettingsV2(file)
        check(restored.get(ClockTiming) == ClockChoice.Untimed && restored.get(TextScale) == 1.5f)
        check(Files.readString(file) == prefs)
        println("2 display transfers, 12s grant, unresolved focus and stale dismissals, unchanged preferences")
        println("P41.20 • 10s solo, pending replacement, focus and touch, 2 shade rows, 4 burst rows, saved clock")
    } finally {
        scope.cancel()
        Files.deleteIfExists(file)
    }
}

package studio.ui.phone

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.ui.phone.notify.PatientTransients

fun main() {
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val requests = mutableListOf<Int>()
        fun host(timeout: Int?) = PatientTransients(
            ComfortPort(scope, MutableStateFlow(ComfortSnapshot(screenReader = true))) {
                requests += it
                timeout
            }
        )
        val first = host(10_000)
        val longer = host(15_000)
        val fallback = host(null)
        val shade = mutableListOf<Any>()
        val conversation = mutableListOf<Any>()
        val item = Any()
        val banner = first.banner(item, 100, 3_000, shade::add)
        banner.focus(2_100, true)
        check(banner.rebind(longer, 2_099) == null && banner.visible)
        val second = checkNotNull(banner.rebind(longer, 4_100))
        check(second.nextCheckMs == 11_000L && !banner.visible && banner.nextCheckMs == null)
        banner.focus(16_100, false)
        check(banner.rebind(longer, 16_100) == null)
        second.tick(15_100)
        check(second.visible && second.nextCheckMs == null)
        second.contact(15_101, true)
        val third = checkNotNull(second.rebind(fallback, 15_102))
        second.contact(15_103, false)
        third.focus(15_104, false)
        check(third.visible && third.nextCheckMs == null)
        third.contact(15_105, false)
        check(!third.visible && shade.single() === item)
        val line = first.line(item, 100, 2_000, conversation::add)
        val restored = checkNotNull(line.rebind(fallback, 10_099))
        check(restored.nextCheckMs == 1L)
        restored.tick(10_100)
        check(!restored.visible && conversation.single() === item)
        val coach = first.coachMark(100, 4_000)
        check(coach.rebind(fallback, 10_100) == null && !coach.visible)
        var cancels = 0
        val armed = first.armedTimeout(100, 1_500) { cancels++ }
        val last = checkNotNull(armed.rebind(longer, 1_100))
        armed.tick(20_100)
        check(cancels == 0 && last.nextCheckMs == 14_000L)
        check(last.rebind(fallback, 15_100) == null && cancels == 1)
        last.tick(20_100)
        check(last.rebind(first, 20_100) == null && cancels == 1)
        check(requests == listOf(3_000, 3_000, 3_000, 2_000, 2_000, 4_000, 4_000, 1_500, 1_500, 1_500))
        println("PatientBindingsTest OK • 4 kinds, 3 ports, 10 queries, 2 retained items, 1 cancellation")
    } finally {
        scope.cancel()
    }
}

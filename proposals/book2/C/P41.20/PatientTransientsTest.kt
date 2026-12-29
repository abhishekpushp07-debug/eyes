package studio.ui.phone

import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.ui.phone.notify.PatientTransients

private fun checkSources(files: Array<String>) {
    val forbidden = Regex("""\bToast\b|\btoast\s*\(""")
    check(forbidden.containsMatchIn("android.widget.Toast.makeText("))
    check(forbidden.containsMatchIn("import android.widget.Toast as Popup"))
    check(forbidden.containsMatchIn("toast ("))
    check(files.isNotEmpty()) { "Supply the production Kotlin and Java files to scan" }
    for (file in files) check(!forbidden.containsMatchIn(Files.readString(Path.of(file)))) { file }
}

fun main(files: Array<String>) {
    checkSources(files)
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val requests = mutableListOf<Int>()
        val phone = ComfortPort(scope, MutableStateFlow(ComfortSnapshot())) {
            requests.add(it)
            10_000
        }
        val patient = PatientTransients(phone)
        val shade = mutableListOf<Any>()
        val conversation = mutableListOf<Any>()
        val item = Any()
        val banner = patient.banner(item, 500, 3_000) { shade.add(it) }
        val line = patient.line(item, 500, 2_000) { conversation.add(it) }
        val coach = patient.coachMark(500, 4_000)
        var cancels = 0
        val armed = patient.armedTimeout(500, 1_500) { cancels++ }
        check(requests == listOf(3_000, 2_000, 4_000, 1_500))
        for (view in listOf(banner, line, coach, armed)) {
            check(view.nextCheckMs == 10_000L)
            view.update(10_499)
            check(view.visible && view.nextCheckMs == 1L && cancels == 0)
            view.update(10_500)
            check(!view.visible && view.nextCheckMs == null)
            view.update(10_510)
        }
        check(cancels == 1 && shade.single() === item && conversation.single() === item)
        val held = patient.banner(item, 0, 1_000) { shade.add(it) }
        held.update(10_000, focused = true)
        check(held.visible && held.nextCheckMs == null)
        held.update(9_999)
        check(held.nextCheckMs == null)
        held.update(30_000, focused = true, touching = true)
        held.update(31_000, touching = true)
        check(held.visible)
        held.update(31_001)
        check(!held.visible)
        val prior = patient.armedTimeout(0, 20_000) { cancels++ }
        check(prior.nextCheckMs == 20_000L)
        prior.close()
        prior.update(25_000)
        check(cancels == 1)
        val late = patient.coachMark(Long.MAX_VALUE - 1, 5_000)
        late.update(Long.MAX_VALUE)
        check(late.nextCheckMs == 9_999L)
        println("P41.20 synthetic • 4 windows, 10000 ms, focus + touch, 1 cancel, 2 retained, ${files.size} files")
    } finally {
        scope.cancel()
    }
}

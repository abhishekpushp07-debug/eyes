package studio.ui.phone

import java.nio.file.Files
import java.nio.file.Path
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
    val requests = mutableListOf<Int>()
    val patient = PatientTransients {
        requests.add(it)
        10_000
    }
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
    val independent = patient.banner(item, 0, 500) { shade.add(it) }
    independent.focus(9_000, true)
    independent.tick(10_000)
    check(independent.visible && independent.nextCheckMs == null)
    independent.contact(10_100, true)
    independent.focus(10_200, false)
    independent.contact(10_150, false)
    independent.tick(10_300)
    check(independent.visible)
    independent.contact(10_301, false)
    check(!independent.visible && shade.size == 3)
    val replaced = patient.banner(item, 0, 500) {}
    replaced.contact(500, true)
    replaced.tick(10_000)
    check(replaced.visible)
    replaced.close()
    replaced.contact(10_001, false)
    check(!replaced.visible)
    println("P41.20 synthetic • 4 window kinds, independent holds, 1 cancel, 3 shade items, ${files.size} files")
}

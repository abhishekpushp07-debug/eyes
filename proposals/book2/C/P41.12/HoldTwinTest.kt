package studio.surfaces

import java.nio.file.Files
import studio.platform.a11y.ComfortSnapshot
import studio.platform.a11y.effective
import studio.platform.settings.Follow
import studio.platform.settings.SettingsV2
import studio.platform.settings.TwoPress
import studio.surfaces.card.FuseChoice
import studio.surfaces.card.FuseChoice.Exit.*
import studio.surfaces.card.FuseChoice.Sample
import studio.surfaces.touch.FusePresses
import studio.surfaces.touch.HoldTwin

fun main() {
    fun sample(age: Long, free: Boolean = false) = Sample(age, if (free) 8000 else 8000 - age, 8000, free)
    fun sheet() = FuseChoice(listOf("A", "B"), "Pass", FuseChoice.Position.SceneRowsTop, sample(0))
    fun bind(question: FuseChoice = sheet()) = FusePresses(
        question, HoldTwin(1000, { it * 3 }) { "Confirm $it" }
    ).apply { update(sample(0), true) }

    val prompt = bind()
    val first = prompt.faces.first()
    check(prompt.update(sample(700), true, first, 599) == null && prompt.disarmInMs == null)
    check(prompt.update(sample(701), true, first) == null && prompt.disarmInMs == 3000L)
    check(prompt.faces.map { it.label } == listOf("Confirm A", "B"))
    check(prompt.update(sample(702), true, first) == null)
    val second = prompt.faces.first()
    check(prompt.update(sample(703), true, second, 700) == null)
    check(prompt.update(sample(3700), true, second) == Choose(0))
    check(prompt.update(sample(3700), true, second) == null && prompt.faces.isEmpty())

    val late = bind()
    late.update(sample(600), true, late.faces.last())
    val stale = late.faces.last()
    late.update(sample(3599), true)
    check(late.disarmInMs == 1L)
    late.update(sample(3600), true)
    check(late.disarmInMs == null && late.faces.last().label == "B")
    check(late.update(sample(3601), true, stale) == null && late.disarmInMs == null)
    late.update(sample(3602), true, late.faces.last())
    late.update(sample(3603), true, late.faces.first())
    check(late.faces.map { it.label } == listOf("Confirm A", "B"))

    val replace = sheet()
    val next = bind(replace)
    next.update(sample(600), true, next.faces.first())
    replace.bind()
    check(next.update(sample(601), true, next.faces.first()) == null && next.disarmInMs == null)
    next.update(sample(7999), true, next.faces.first())
    check(next.update(sample(8000), true, next.faces.first()) == Timeout)
    check(next.faces.isEmpty() && next.disarmInMs == null)

    val pass = bind()
    pass.update(sample(700, true), true)
    check(pass.update(sample(701, true), true, pass.faces.last()) == null)
    check(pass.update(sample(702, true), true, pass.faces.last()) == Timeout)

    val dir = Files.createTempDirectory("hold")
    val file = dir.resolve("prefs")
    try {
        val store = SettingsV2(file)
        for (saved in Follow.entries) {
            store.set(TwoPress, saved)
            val revision = store.changes.value
            val restored = SettingsV2(file)
            val trial = bind()
            fun active(reader: Boolean) = ComfortSnapshot(screenReader = reader)
                .effective(TwoPress, restored.get(TwoPress))
            check(active(true) && active(false) == (saved == Follow.On))
            check(trial.update(sample(600), active(true), trial.faces.last()) == null)
            check(trial.update(sample(700), active(true), trial.faces.last()) == Choose(1))
            check(store.changes.value == revision && SettingsV2(file).get(TwoPress) == saved)
        }
    } finally {
        Files.deleteIfExists(file)
        Files.delete(dir)
    }
    val toggle = bind()
    toggle.update(sample(700), true, toggle.faces.first())
    check(toggle.update(sample(701), false, toggle.faces.first()) == null && toggle.disarmInMs == null)
    check(toggle.update(sample(702), false, toggle.faces.first()) == Choose(0))
    println("HoldTwinTest OK • lockout, labels, expiry, replay, replacement, deadline, pass, 3 saved modes, plain tap")
}

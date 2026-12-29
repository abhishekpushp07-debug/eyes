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
import studio.surfaces.touch.FinalPresses
import studio.surfaces.touch.HoldTwin

fun main() {
    fun sample(age: Long, free: Boolean = false) = Sample(age, if (free) 8000 else 8000 - age, 8000, free)
    fun sheet() = FuseChoice(listOf("A", "B"), "Pass", FuseChoice.Position.SceneRowsTop, sample(0))
    fun bind(question: FuseChoice = sheet(), reader: Boolean = false, age: Long = 0) = FusePresses(
        question, HoldTwin(1000, { it * 3 }) { "Confirm $it" }, reader, age
    ).apply { update(sample(age), true) }

    val resumed = FuseChoice(listOf("A", "B"), "Pass", FuseChoice.Position.SheetTop, sample(3000))
    val bound = bind(resumed, age = 3000)
    for (age in listOf(2000L, 2001L, 2999L)) {
        check(bound.update(sample(age), true, bound.faces.first(), reader = true) == null)
        check(bound.disarmInMs == null && bound.faces.size == 2)
    }
    check(bound.update(sample(3001), true, bound.faces.first(), 2999) == null && bound.disarmInMs == null)
    check(bound.update(sample(3002), true, bound.faces.first()) == null && bound.disarmInMs == 3000L)
    check(bound.update(sample(3003), true, bound.faces.first()) == Choose(0))

    val reading = bind(reader = true)
    for (age in listOf(600L, 1199L)) {
        check(reading.update(sample(age), false, reading.faces.first()) == null)
        check(reading.faces.map { it.label } == listOf("A", "B") && reading.disarmInMs == null)
    }
    reading.update(sample(1200), false, reading.faces.first())
    check(reading.faces.first().label == "Confirm A")
    check(reading.update(sample(1201), false, reading.faces.first()) == Choose(0))
    val live = bind()
    live.update(sample(600), true, live.faces.first())
    check(live.update(sample(700), true, live.faces.first(), reader = true) == null)
    check(live.disarmInMs == null && live.faces.size == 2)
    check(live.update(sample(1200), false, live.faces.first(), 1199) == null && live.disarmInMs == null)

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
    val old = bind(replace)
    old.update(sample(600), true, old.faces.first())
    val staleFace = old.faces.first()
    val next = bind(replace)
    check(old.update(sample(8000), true, staleFace, reader = true) == null && old.faces.isEmpty())
    check(next.update(sample(601), true, staleFace) == null && next.disarmInMs == null)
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
            for (reader in listOf(false, true)) {
                val enabled = restored.get(TwoPress) == Follow.On
                val bar = FinalPresses("A", "Send", true, HoldTwin(800, { 2000 }) { "Confirm $it" })
                bar.update(0, enabled, reader)
                check(bar.update(1, enabled, reader, bar.face) == null)
                val retired = checkNotNull(bar.face)
                check(bar.update(500, enabled, !reader, retired, 2) == null)
                check(bar.face !== retired && bar.face?.label == "Send" && bar.disarmInMs == null)
                check(bar.update(501, enabled, !reader, bar.face, 499) == null && bar.disarmInMs == null)
                if (active(!reader)) {
                    check(bar.update(502, enabled, !reader, bar.face) == null && bar.disarmInMs == 2000L)
                }
                check(bar.update(902, enabled, !reader, bar.face, 502) == "A")
            }
            check(trial.update(sample(600), active(true), trial.faces.last()) == null)
            check(trial.update(sample(700), active(true), trial.faces.last()) == Choose(1))
            for (reader in listOf(false, true)) {
                val enabled = restored.get(TwoPress) == Follow.On
                for (kind in listOf("row", "interval", "ring", "words", "set", "tie", "close")) {
                    fun bar(commit: Boolean) = FinalPresses(
                        kind, "Send", commit, HoldTwin(1000, { it * 3 }) { "Confirm $it" }
                    ).apply { update(0, enabled, reader) }
                    val retry = bar(false)
                    check(retry.update(1, enabled, reader, retry.face) == kind)
                    val final = bar(true)
                    val firstFace = checkNotNull(final.face)
                    check(final.update(399, enabled, reader, firstFace, 0) == null)
                    if (active(reader)) {
                        check(final.face?.label == "Confirm Send" && final.disarmInMs == 3000L)
                        val expired = final.face
                        check(final.update(3399, enabled, reader, expired) == null && final.face?.label == "Send")
                        check(final.update(3400, enabled, reader, final.face) == null)
                        check(final.update(3401, enabled, reader, final.face) == kind)
                    } else {
                        check(final.update(799, enabled, reader, firstFace, 399) == kind)
                    }
                    check(final.face == null && final.update(4000, enabled, reader, firstFace) == null)
                }
            }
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
    println("1200 ms reader gate, live switch, handoff, 7 synthetic answers x 3 saved modes x 2 reader states passed")
    println("Restored question at 3000 ms, delayed gestures and six reader ownership changes passed")
    println("HoldTwinTest OK • lockout, labels, expiry, replay, replacement, deadline, pass, 3 saved modes, plain tap")
}

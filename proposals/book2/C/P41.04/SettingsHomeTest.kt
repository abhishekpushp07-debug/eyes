package studio.ui.hub

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.*
import studio.platform.settings.*
import studio.ui.hub.settings.*

internal fun fixture(opener: Opener, test: (SettingsHome, MutableStateFlow<ComfortSnapshot>, SettingsStore,
    List<SettingsSample>, List<Opener>) -> Unit) {
    val dir = Files.createTempDirectory("settings-home-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val input = MutableStateFlow(ComfortSnapshot())
        val store = SettingsV2(dir.resolve("settings"))
        val applied = mutableListOf<SettingsSample>()
        val exits = mutableListOf<Opener>()
        val linked = MutableStateFlow<Map<Section, List<SettingRow>>>(emptyMap())
        val times = listOf("Standard", "Extended", "Untimed")
        fun setTime(index: Int) {
            linked.value = mapOf(Section.Time to listOf(
                SettingRow("Answer time", "Give yourself more time to answer.", times[index]) {
                    setTime((index + 1) % times.size)
                }
            ))
        }
        setTime(0)
        val home = SettingsHome(scope, store, ComfortPort(scope, input), TitleId("sample"), opener, linked,
            { applied += it }, { exits += it })
        test(home, input, store, applied, exits)
        val saved = SettingsV2(dir.resolve("settings"))
        check(saved.get(TextScale) == store.get(TextScale))
        check(saved.get(Captions, TitleId("sample")) == store.get(Captions, TitleId("sample")))
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}

fun main() {
    for (opener in Opener.entries) fixture(opener) { home, phone, store, applied, exits ->
        fun rows() = home.view.value.rows
        fun press(label: String) = rows().single { it.label == label }.activate()
        check(rows().map { it.label } == listOf("Reading", "Sound and captions", "Motion and light", "Time",
            "Touch", "Guidance", "How the days arrive", "Language", "About"))
        val enter = rows().first()
        enter.activate()
        val oldSize = rows().first()
        press("Text size")
        check(rows().first().sample == applied.last() && applied.last().fontScale == 1.25f)
        check("Follows your phone" in rows().last().spoken)
        phone.value = ComfortSnapshot(fontScale = 1.8f, boldText = true, contrast = 1f, screenReader = true)
        check(applied.last().fontScale == 2f && applied.last().bold)
        press("Bold text")
        check(rows().last().source == null)
        press("Bold text")
        check(!applied.last().bold)
        store.set(HighContrast, Follow.Off)
        store.set(TwoPress, Follow.Off)
        check(applied.last().contrast && applied.last().twoPress)
        home.back()
        press("Reading")
        oldSize.activate()
        check(store.get(TextScale) == 1.25f)
        home.back()
        press("Motion and light")
        check("requires" in rows().last().spoken)
        phone.value = ComfortSnapshot()
        check(!applied.last().contrast && !applied.last().twoPress)
        press("Reduce motion")
        check(applied.last().reducedMotion)
        home.back()
        press("Sound and captions")
        val caption = rows().single()
        caption.activate()
        check(applied.last().captions && store.get(Captions) == Follow.System)
        home.back()
        press("Time")
        press("Answer time")
        check(rows().single().value == "Extended")
        home.back()
        check(exits.isEmpty())
        val appliedCount = applied.size
        home.back()
        home.back()
        enter.activate()
        caption.activate()
        phone.value = ComfortSnapshot(fontScale = 2f)
        check(home.view.value.section == null && applied.size == appliedCount)
        check(store.get(Captions, TitleId("sample")) == Follow.On)
        check(exits == listOf(opener))
    }
    Opener.entries.forEach(::replacedReading)
    println("P41.04 synthetic | 9 sections, 3 hidden, both openers, live sample/session and reopen passed")
}

private fun replacedReading(opener: Opener) {
    val dir = Files.createTempDirectory("settings-reading-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val store = SettingsV2(dir.resolve("settings"))
        val input = MutableStateFlow(ComfortSnapshot())
        val phone = object : SystemComfort by ComfortPort(scope, input) { override val reported = input }
        val applied = mutableListOf<SettingsSample>()
        val screens = mutableListOf<SettingsView>()
        var replace: (() -> Unit)? = null
        val home = SettingsHome(scope, store, phone, null, opener, MutableStateFlow(emptyMap()),
            { applied += it }, { check(it == opener) }) { sample ->
            val plain = get(PlainBubbles)
            val action = replace
            replace = null
            action?.invoke()
            listOf(SettingRow("Plain bubbles", "Use a solid background.", plain.toString(), sample = sample) {
                set(PlainBubbles, !get(PlainBubbles))
            })
        }
        scope.launch { home.view.collect { screens += it } }
        fun enter() = home.view.value.rows.single { it.label == "Reading" }.activate()
        enter()
        val old = screens.last().rows.last()
        val start = screens.size
        replace = {
            store.set(PlainBubbles, true)
            input.value = ComfortSnapshot(fontScale = 2f, boldText = true)
        }
        input.value = ComfortSnapshot(fontScale = 1.5f)
        val screen = screens.drop(start).single()
        check(screen.rows.last().value == "true" && screen.rows.all { it.sample == screen.session })
        check(screen.session.fontScale == 2f && screen.session.bold)
        check(applied == listOf(screens.first().session, screen.session))
        repeat(2) { old.activate() }
        check(store.get(PlainBubbles) && store.changes.value == 3L)
        val before = screens.size
        replace = home::back
        input.value = ComfortSnapshot()
        check(screens.drop(before).single().section == null)
        enter()
        old.activate()
        check(store.get(PlainBubbles) && store.changes.value == 3L)
        home.back()
        home.back()
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}

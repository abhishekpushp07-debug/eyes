package studio.ui.hub

import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.*
import studio.platform.settings.*
import studio.ui.hub.settings.*

internal fun fixture(
    opener: Opener, savedScale: Float? = null,
    test: (SettingsHome, MutableStateFlow<ComfortSnapshot>, SettingsStore, List<SettingsSample>, List<Opener>) -> Unit
) {
    val dir = Files.createTempDirectory("settings-home-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val input = MutableStateFlow(ComfortSnapshot())
        val file = dir.resolve("settings")
        if (savedScale != null) SettingsV2(file).set(TextScale, savedScale)
        val store = SettingsV2(file)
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
        check(rows().first().spoken == "Text size. Text grows up to twice its usual size. 125%")
        check(rows().last().spoken == "Bold text. Letters have thicker strokes. Off. Follows your phone")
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
    for (opener in Opener.entries) for (choice in listOf(ClockChoice.Standard, ClockChoice.Extended)) {
        replacedTime(opener, choice)
    }
    Opener.entries.forEach(::focusedTime)
    for (opener in Opener.entries) for (replace in listOf(false, true)) pendingTime(opener, replace)
    Opener.entries.forEach(::readbackTime)
    println("P41.04 queued Time | both openers, 2 reversed phone reports blocked, 2 fresh reads accepted")
    println("P41.04 delayed Time | both openers, 4 lost replies, 2 verified readbacks after Back")
    println("P41.04 pending Time | 4 lost replies, 2 identical replacements, 4 fresh saves after Back")
    println("P41.04 nested input | 6 reader presses and 6 taps blocked during 4 refusals and 2 saves")
    println("P41.04 focused Time | 2 accepted no-ops, 4 writer refusals, 4 queued refusals, 2 saved edits and exits")
    println("P41.04 linked Time | 4 replacements, 2 equal descriptions, 4 saved edits and returns")
    println("P41.04 synthetic | 9 sections, 3 hidden, both openers, live sample/session and reopen passed")
}

private fun readbackTime(opener: Opener) {
    val dir = Files.createTempDirectory("settings-readback-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val file = dir.resolve("clock")
        val clock = SettingsV2(file)
        val phone = ComfortPort(scope, MutableStateFlow(ComfortSnapshot(screenReader = true)))
        val store = SettingsV2(dir.resolve("settings"))
        val opening = Any()
        val linked = MutableStateFlow<Map<Section, List<SettingRow>>>(emptyMap())
        val lost = IllegalStateException("Clock reply missing")
        val exits = mutableListOf<Opener>()
        val key = Any()
        fun bind(value: ClockChoice) {
            val row = SettingRow("Time", "Adjust timing", value.name, editKey = key) {
                val choices = ClockChoice.entries
                clock.set(ClockTiming, choices[(clock.get(ClockTiming).ordinal + 1) % choices.size])
                throw lost
            }
            linked.value = mapOf(Section.Time to listOf(row))
        }
        val home = SettingsHome(scope, store, phone, null, opener, linked, {}, { exits += it })
        fun enter(): SettingsView {
            val root = home.view.value
            check(home.activate(root, root.rows.single { it.label == "Time" }))
            return home.view.value
        }
        fun write(screen: SettingsView) {
            check(runCatching { home.activate(screen, screen.rows.single()) }.exceptionOrNull() === lost)
            check(home.view.value === screen && store.changes.value == 0L)
        }
        fun read(screen: SettingsView) = checkNotNull(home.beginReadback(screen, opening, opening))
        bind(ClockChoice.Standard)
        val first = enter()
        write(first)
        val prior = read(first)
        check(home.back(first))
        val again = enter()
        val delayed = read(again)
        val old = SettingsV2(file).get(ClockTiming)
        check(old == ClockChoice.Extended)
        // A separate writer can commit without changing any inputs to the current screen.
        write(again)
        check(!home.publishReadback(delayed, opening) { bind(old) }) { "Old result published over a newer edit" }
        val superseded = read(again)
        val latest = read(again)
        check(home.beginReadback(first, opening, opening) == null)
        check(home.beginReadback(again, opening, Any()) == null)
        check(!home.publishReadback(prior, opening) { error("Previous page") })
        check(!home.publishReadback(superseded, opening) { error("Superseded read") })
        val saved = Files.readAllBytes(file)
        val actual = SettingsV2(file).get(ClockTiming)
        check(actual == ClockChoice.Untimed && clock.changes.value == 2L)
        check(home.publishReadback(latest, opening) {
            check(home.beginReadback(again, opening, opening) == null)
            bind(actual)
        })
        val shown = home.view.value
        check(shown.rows.single().spoken == "Time. Adjust timing. Untimed")
        val noChange = read(shown)
        check(home.publishReadback(noChange, opening) {})
        check(!home.publishReadback(noChange, opening) { error("Duplicate") })
        check(Files.readAllBytes(file).contentEquals(saved))
        check(home.back(shown) && home.back(home.view.value) && exits == listOf(opener))
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}

private fun pendingTime(opener: Opener, replace: Boolean) {
    val dir = Files.createTempDirectory("settings-pending-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val file = dir.resolve("settings")
        val store = SettingsV2(file)
        val phone = ComfortPort(scope, MutableStateFlow(ComfortSnapshot(screenReader = true)))
        val linked = MutableStateFlow<Map<Section, List<SettingRow>>>(emptyMap())
        val lost = IllegalStateException("Missing acknowledgement")
        val calls = mutableListOf<Int>()
        val exits = mutableListOf<Opener>()
        var sibling = 0
        val other = SettingRow("Other", "Check", "Ready") { sibling++ }
        fun publish(visit: Int, choice: ClockChoice) {
            val row = SettingRow("Clock", "Adjust", choice.name, activate = SettingAction {
                calls += visit
                store.set(ClockTiming, ClockChoice.entries[(choice.ordinal + 1) % ClockChoice.entries.size])
                if (calls.size == 1) {
                    if (replace) publish(1, choice)
                    throw lost
                }
                true
            })
            linked.value = mapOf(Section.Time to listOf(row, other))
        }
        publish(0, ClockChoice.Standard)
        val home = SettingsHome(scope, store, phone, null, opener, linked, {}, { exits += it })
        fun enter(): SettingsView {
            val root = home.view.value
            check(home.activate(root, root.rows.single { it.label == "Time" }))
            return home.view.value
        }
        val first = enter()
        val old = first.rows.first()
        check(runCatching { home.activate(first, old) }.exceptionOrNull() === lost)
        val saved = Files.readAllBytes(file)
        val pending = home.view.value
        val waiting = pending.rows.first()
        check(waiting.spoken == old.spoken && !home.activate(pending, old))
        check(!home.activate(pending, waiting)) { "$opener replayed a pending edit, replacement=$replace" }
        waiting.activate()
        check(home.activate(pending, pending.rows.last()) && sibling == 1 && home.back(pending))
        // An in-flight response can briefly clear the section and then restore the uncertain callback.
        val unresolved = linked.value.getValue(Section.Time).first()
        linked.value = emptyMap()
        linked.value = mapOf(Section.Time to listOf(unresolved.copy(), other))
        val again = enter()
        check(!home.activate(again, waiting) && !home.activate(again, again.rows.first())) {
            "$opener replayed an unresolved edit after Back and delayed publication, replacement=$replace"
        }
        old.activate()
        waiting.activate()
        again.rows.first().activate()
        check(calls == listOf(0) && store.changes.value == 1L && Files.readAllBytes(file).contentEquals(saved))
        val actual = SettingsV2(file).get(ClockTiming)
        check(actual == ClockChoice.Extended)
        publish(2, actual)
        val ready = home.view.value
        check(ready.rows.first().spoken == "Clock. Adjust. Extended")
        check(home.activate(ready, ready.rows.first()) && calls == listOf(0, 2))
        check(store.changes.value == 2L && SettingsV2(file).get(ClockTiming) == ClockChoice.Untimed)
        check(home.back(home.view.value) && home.back(home.view.value) && exits == listOf(opener))
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}

private fun focusedTime(opener: Opener) {
    val queue = ArrayDeque<Runnable>()
    val scope = CoroutineScope(object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = queue.addLast(block)
    })
    fun draw() { while (queue.isNotEmpty()) queue.removeFirst().run() }
    val dir = Files.createTempDirectory("settings-focus-")
    try {
        val file = dir.resolve("settings")
        val store = SettingsV2(file)
        store.set(ClockTiming, ClockChoice.Standard)
        val saved = Files.readAllBytes(file)
        val revision = store.changes.value
        var active = 0
        val attempts = mutableListOf<Int>()
        var duringWrite: (() -> Unit)? = null
        val exits = mutableListOf<Opener>()
        val linked = MutableStateFlow<Map<Section, List<SettingRow>>>(emptyMap())
        fun publish(owner: Int, value: String = store.get(ClockTiming).name) {
            val action = SettingAction {
                attempts += owner
                val nested = duringWrite
                duringWrite = null
                nested?.invoke()
                if (owner != active) return@SettingAction false
                store.set(ClockTiming, if (owner == 0) ClockChoice.Standard else ClockChoice.Extended)
                if (store.changes.value != revision) publish(owner)
                true
            }
            linked.value = mapOf(Section.Time to listOf(
                SettingRow("Answer time", "Allow more time", value, activate = action)
            ))
        }
        publish(0)
        val reports = MutableStateFlow(ComfortSnapshot(fontScale = 2f, screenReader = true))
        val phone = ComfortPort(scope + Dispatchers.Unconfined, reports)
        val home = SettingsHome(scope, store, phone, null, opener, linked, {}, { exits += it })
        fun screen(): SettingsView {
            draw()
            return home.view.value
        }
        fun enter(): SettingsView {
            val root = screen()
            check(home.activate(root, root.rows.single { it.label == "Time" }))
            return screen().also { check(it.section == Section.Time) }
        }
        fun pressWithNestedInput(screen: SettingsView): Boolean {
            val row = screen.rows.single()
            duringWrite = {
                val started = attempts.size
                val accepted = home.activate(screen, row)
                row.activate()
                check(!accepted && attempts.size == started) { "$opener re-entered the active settings writer" }
            }
            val accepted = home.activate(screen, row)
            check(duringWrite == null)
            return accepted
        }
        fun replace(before: SettingsView, owner: Int): SettingsView {
            val focused = before.rows.single()
            active = owner
            check(!pressWithNestedInput(before)) { "$opener reported success for a retired writer" }
            check(screen() === before && focused.spoken == "Answer time. Allow more time. Standard")
            publish(owner)
            check(home.view.value === before)
            check(!home.activate(before, focused)) { "$opener accepted queued owner $owner with obsolete focus" }
            check(!home.back(before))
            val next = screen()
            check(next !== before && next.rows.single().spoken == focused.spoken)
            check(!home.activate(next, focused) && !home.activate(before, next.rows.single()))
            check(revision == store.changes.value && Files.readAllBytes(file).contentEquals(saved))
            return next
        }
        val original = enter()
        val opening = Any()
        fun read() = checkNotNull(home.beginReadback(original, opening, opening))
        val delayed = read()
        val onDisk = SettingsV2(file).get(ClockTiming).name
        // The phone publishes both changes before the display collector gets a turn.
        val before = phone.reported.value
        reports.value = before.copy(fontScale = 1f)
        check(phone.reported.value.fontScale == 1f && home.view.value === original)
        reports.value = before
        check(phone.reported.value == before && phone.reported.value !== before && home.view.value === original)
        check(!home.publishReadback(delayed, opening) { publish(0, onDisk) }) {
            "$opener installed a read from before the phone changed and reverted"
        }
        check(screen() === original && original.session.fontScale == 2f)
        val fresh = read()
        check(!home.publishReadback(delayed, opening) { error("Stale read displaced a fresh read") })
        val verified = SettingsV2(file).get(ClockTiming).name
        check(verified == onDisk && home.publishReadback(fresh, opening) { publish(0, verified) })
        val ready = screen()
        check(ready !== original && !home.activate(original, original.rows.single()))
        check(home.activate(ready, ready.rows.single()) && screen() === ready)
        val first = replace(ready, 1)
        check(home.back(first) && !home.back(first))
        val again = enter()
        check(!home.activate(first, first.rows.single()) && !home.activate(again, first.rows.single()))
        val latest = replace(again, 2)
        val row = latest.rows.single()
        check(!home.activate(latest, row.copy()))
        check(pressWithNestedInput(latest) && !home.activate(latest, row))
        val edited = screen()
        val updated = edited.rows.single()
        check(updated.value == "Extended" && updated.spoken == "Answer time. Allow more time. Extended")
        check(attempts == listOf(0, 0, 1, 2) && store.changes.value == revision + 1)
        check(SettingsV2(file).get(ClockTiming) == ClockChoice.Extended)
        check(home.back(edited))
        val root = screen()
        check(home.back(root) && !home.back(root) && exits == listOf(opener))
    } finally {
        scope.cancel()
        draw()
        dir.toFile().deleteRecursively()
    }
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

private fun replacedTime(opener: Opener, choice: ClockChoice) {
    val dir = Files.createTempDirectory("settings-time-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val file = dir.resolve("settings")
        val store = SettingsV2(file)
        store.set(ClockTiming, ClockChoice.Standard)
        val writes = mutableListOf<String>()
        val exits = mutableListOf<Opener>()
        val linked = MutableStateFlow<Map<Section, List<SettingRow>>>(emptyMap())
        fun publish(owner: String) {
            val current = store.get(ClockTiming)
            val row = SettingRow("Answer time", "Give yourself more time to answer.", current.name) {
                writes += owner
                store.set(ClockTiming, ClockChoice.entries[(current.ordinal + 1) % ClockChoice.entries.size])
                publish(owner)
            }
            linked.value = mapOf(Section.Time to listOf(row))
        }
        publish("first")
        val phone = ComfortPort(scope, MutableStateFlow(ComfortSnapshot(screenReader = true)))
        val home = SettingsHome(scope, store, phone, null, opener, linked, {}, { exits += it })
        fun enter() = home.view.value.rows.single { it.label == "Time" }.activate()
        fun time() = home.view.value.rows.single()
        enter()
        val old = time()
        store.set(ClockTiming, choice)
        publish("second")
        val fresh = time()
        check(fresh.value == choice.name && fresh.value in fresh.spoken)
        check((old.spoken == fresh.spoken) == (choice == ClockChoice.Standard))
        val saved = Files.readAllBytes(file)
        val revision = store.changes.value
        old.activate()
        check(writes.isEmpty() && store.changes.value == revision && Files.readAllBytes(file).contentEquals(saved)) {
            "$opener $choice retired Time action wrote through $writes"
        }
        linked.value += Section.Language to emptyList()
        fresh.activate()
        val expected = if (choice == ClockChoice.Standard) ClockChoice.Extended else ClockChoice.Untimed
        check(writes == listOf("second") && time().value == expected.name && expected.name in time().spoken)
        val last = time()
        fresh.activate()
        home.back()
        enter()
        listOf(old, fresh, last).forEach { it.activate() }
        check(time().value == expected.name && exits.isEmpty())
        home.back()
        home.back()
        last.activate()
        check(exits == listOf(opener) && writes == listOf("second") && store.changes.value == revision + 1)
        check(SettingsV2(file).get(ClockTiming) == expected)
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}

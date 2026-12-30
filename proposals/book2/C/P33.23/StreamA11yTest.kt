package studio.apps.stream

import java.io.IOException
import java.util.concurrent.CancellationException
import studio.apps.stream.StreamA11y.Button
import studio.apps.stream.StreamA11y.Press
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.script.model.ir.StreamEffect.*
import studio.surfaces.card.FuseChoice
import studio.surfaces.card.FuseChoice.Sample
import studio.surfaces.touch.FusePresses
import studio.surfaces.touch.HoldTwin
import studio.ui.phone.shell.FloatDock.IntSize
import studio.ui.phone.shell.FloatingStream
import studio.ui.phone.shell.SpanClock

private fun visit(heard: MutableList<String>, afterAnnouncement: () -> Unit = {}) = StreamA11y(
    "Live", "Let the moment pass",
    { when (it) {
        LightsDown -> "Dim"
        WhiteOut -> "Light"
        Cut -> "End"
    } },
    { "Until $it" }, "Last minute", { "Length $it" }, {
        heard.add(it)
        afterAnnouncement()
    },
)

private fun List<Button>.click(name: String) = single { it.name == name }.activate()

private fun Fuse.sample() = Sample(prompt.ageMs, remainingUnits, durationUnits, prompt.untimed)

private fun miniEvening() {
    val run = RealtimeRun(120_000, StoryInstant(62), listOf(
        Cue(1, 1), Cue(2, 50_000), Cue(3, 60_000), Cue(4, 61_000), Cue(5, 62_000), Cue(6, 120_000)
    ))
    val clock = SpanClock(60, run.entered, Rate.Standard, { a, b -> "$a $b" }, {})
    val heard = mutableListOf<String>()
    val visit = visit(heard)
    var host = visit.attach()
    var owner = checkNotNull(run.restore(run.checkpoint(), 0))
    fun sample(now: Long) {
        check(owner.tick(now))
        val state = run.checkpoint()
        clock.sample(state.span, state.rate, false)
        clock.label?.let { host.span(0, it.end, it.time == "01:01") }
        // Replay the committed prefix on every refresh, including after a host replacement.
        for (event in run.journal().filterIsInstance<Reveal>()) when (event.item) {
            1 -> host.caption(0, "A")
            2 -> host.caption(1, "B")
            3 -> host.caption(2, "B")
            4 -> host.effect(0, LightsDown)
            5 -> host.effect(1, WhiteOut)
            6 -> host.effect(2, Cut)
        }
    }
    sample(0)
    sample(1)
    val shell = FloatingStream(IntSize(320, 560), IntSize(100, 80), IntSize(48, 48), 48)
    val opening = FloatingStream.Opening()
    val live = FloatingStream.Live(opening, "field", "Live", listOf("A"))
    shell.bind(FloatingStream.Shell(live))
    val target = checkNotNull(shell.target)
    val button = checkNotNull(host.window(target.content.newest) {
        if (shell.activate(target) !== opening) return@window false
        shell.bind(FloatingStream.Shell(live, pageOpen = true))
        host.window(null, null)
        true
    })
    check(button.state == "A" && listOf(button).click("Live"))
    check(shell.target == null && !button.activate())
    check(owner.change(30_000, Rate.DoubleTime))
    val old = owner
    val oldHost = host
    val saved = checkNotNull(owner.pause(50_000))
    host.pause()
    oldHost.caption(99, "Stale")
    owner = checkNotNull(run.restore(saved, 650_000))
    host = visit.attach()
    oldHost.pause()
    check(!old.tick(800_000))
    check(owner.change(650_000, Rate.Extended))
    sample(709_999)
    check(heard == listOf("Until 01:02", "A", "B"))
    sample(710_000)
    sample(710_000)
    check(heard.takeLast(2) == listOf("Last minute", "B"))
    sample(725_000)
    check(owner.change(725_000, Rate.Untimed))
    check(owner.open(725_000, 7, 8_000))
    val start = run.checkpoint().activeMs
    var now = 725_000L
    fun current() = checkNotNull(owner.fuse(now, 7)).sample()
    val sheet = FuseChoice(listOf("Option"), "Let the moment pass", FuseChoice.Position.SheetTop, current())
    fun bind(): List<Button> {
        val rows = sheet.rows
        return host.fuse(0, 8_000, rows.dropLast(1).map { it.label }, { Press(true, current().ageMs) }) { option ->
            val sample = current()
            when (sheet.tap(rows[option ?: rows.lastIndex], sample.ageMs, sample)) {
                FuseChoice.Exit.Timeout -> owner.choose(now, 7, null)
                else -> error("Unexpected exit")
            }
        }
    }
    val stale = bind()
    now = 726_199
    sample(now)
    check(!stale.click("Option") && !stale.click("Let the moment pass"))
    host = visit.attach()
    sheet.bind()
    val actions = bind()
    now++
    sample(now)
    check(!stale.click("Option") && actions.click("Let the moment pass"))
    check(!actions.click("Let the moment pass") && bind().isEmpty())
    val result = run.journal().filterIsInstance<Decision>().single()
    check(result == Decision(7, start + 1_200, true) && owner.consume(result))
    check(owner.change(now, Rate.Standard))
    sample(781_199)
    check(clock.label != null)
    sample(781_200)
    check(clock.label == null)
    check(run.history() == listOf(Edit(0, Rate.Standard), Edit(30_000, Rate.DoubleTime),
        Edit(50_000, Rate.Extended), Edit(start, Rate.Untimed), Edit(start + 1_200, Rate.Standard)))
    check(heard == listOf("Until 01:02", "A", "B", "Last minute", "B", "Dim", "Light", "Length 8000", "End"))
}

private fun editedFuseOnReturn() {
    val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
    var owner = checkNotNull(run.restore(run.checkpoint(), 0))
    check(owner.open(0, 4, 1_000))
    val sheet = FuseChoice(listOf("A"), "Pass", FuseChoice.Position.SheetTop, checkNotNull(owner.fuse(0, 4)).sample())
    var touch = sheet.bind(reader = true)
    var now = 200L
    fun line() = checkNotNull(owner.fuse(now, 4)).sample()
    fun fraction(): Float {
        check(touch.update(line()) == null)
        var value = -1f
        sheet.draw { _, line -> value = line }
        return value
    }
    check(fraction() == 0.8f && owner.change(now, Rate.Extended))
    check(owner.prompt(now, 4) == Prompt(200, 1_000, 2_400, false) && fraction() == 0.8f)

    lateinit var host: StreamA11y.Host
    lateinit var readerRows: List<Button>
    fun bind(reader: Boolean): List<Button> {
        val selected = owner
        val sheetHost = touch
        val initial = checkNotNull(selected.prompt(now, 4)).initialMs
        return host.fuseAt(0, initial, listOf("A"), reader, { now },
            { selected.prompt(it, 4)?.ageMs }) { at, option ->
            selected.choose(at, 4, option).also { accepted -> if (accepted) sheetHost.pause() }
        }
    }
    val heard = mutableListOf<String>()
    val access = visit(heard) { readerRows = bind(true) }
    host = access.attach()
    check(bind(false).isEmpty())
    now = 1_199
    check(!readerRows.click("A") && fraction() == 0.467f)
    val old = touch
    val oldRow = sheet.rows.single()
    check(old.down(1, oldRow, line()) == null)
    val paused = checkNotNull(owner.pause(now))
    host.pause()
    old.pause()
    check(sheet.rows.isEmpty())
    now += 600_000
    owner = checkNotNull(run.restore(paused, now))
    host = access.attach()
    touch = sheet.bind(reader = true)
    val fresh = bind(true)
    check(fraction() == 0.467f && !fresh.click("A"))
    val row = sheet.rows.single()
    check(touch.down(2, row, line()) == null)
    now++
    check(old.up(1, oldRow, line()) == null && touch.up(2, row, line()) == null)
    check(fraction() == 2_800f / 6_000f)
    val boundary = line()
    check(touch.down(3, row, boundary) == null)
    check(!readerRows.click("A") && fresh.click("A") && !fresh.click("A"))
    check(sheet.rows.isEmpty() && touch.up(3, row, boundary) == null)
    val receipt = run.journal().single() as Decision
    check(receipt == Decision(4, 1_200, 0) && owner.consume(receipt) && !owner.consume(receipt))
    check(heard == listOf("Length 1000"))
    check(run.history() == listOf(Edit(0, Rate.Standard), Edit(200, Rate.Extended)))
}

private fun oldInputsAndFreshOccurrences() {
    val heard = mutableListOf<String>()
    val visit = visit(heard)
    val host = visit.attach()
    var press: Press? = Press(true, 1_300, 1_199)
    val results = mutableListOf<Int?>()
    val labels = mutableListOf("One", "Two")
    lateinit var current: List<Button>
    fun bind(id: Long) = host.fuse(id, 4_000, labels, { press }) {
        check(!current.click("One"))
        results.add(it)
    }
    val first = bind(0)
    current = first
    check(!first.click("One"))
    press = Press(false, 599)
    check(!first.click("One"))
    press = Press(false, 600)
    labels.removeAt(1)
    check(first.click("Two"))
    val second = bind(1)
    current = second
    check(!first.click("One") && bind(0).isEmpty())
    press = null
    check(!second.click("One"))
    press = Press(true, 1_200)
    check(second.click("Let the moment pass"))
    check(results == listOf(1, null))
    host.span(0, "01:02", true)
    host.span(1, "01:02", true)
    host.span(0, "01:02", true)
    check(heard == listOf("Length 4000", "Length 4000", "Until 01:02", "Last minute",
        "Until 01:02", "Last minute"))
}

private fun directorActionsOnReturn() {
    val run = RealtimeRun(120_000, StoryInstant(62), listOf(Cue(1, 2_000)))
    val heard = mutableListOf<String>()
    val visit = visit(heard)
    var now = 0L
    var owner = checkNotNull(run.restore(run.checkpoint(), now))
    var host = visit.attach()
    fun bind(id: Int): List<Button> {
        val selected = owner
        val prompt = checkNotNull(selected.prompt(now, id))
        return host.fuseAt(id.toLong(), prompt.initialMs, listOf("Zero", "One"), true, { now },
            { selected.prompt(it, id)?.ageMs }) { at, option -> selected.choose(at, id, option) }
    }
    check(owner.open(now, 7, 8_000, 2))
    val old = bind(7)
    check(owner.change(600, Rate.DoubleTime))
    val cp = checkNotNull(owner.pause(1_199))
    host.pause()
    now = 800_000
    owner = checkNotNull(run.restore(cp, now))
    host = visit.attach()
    val rows = bind(7)
    check(!old.click("One") && !rows.click("Zero"))
    now++
    check(rows.click("Let the moment pass") && !rows.click("Zero"))
    check(run.journal() == listOf(Decision(7, 1_200, null)))
    check(owner.change(now, Rate.Untimed) && owner.open(now, 8, 8_000, 2))
    val untimed = bind(8)
    now += 1_200
    check(untimed.click("Let the moment pass") && run.journal().last() == Decision(8, 2_400, null))
    check(run.journal().none { it is Reveal })
    check(owner.open(now, 9, 8_000, 2))
    val zero = bind(9)
    now += 1_200
    check(zero.click("Zero") && run.journal().last() == Decision(9, 3_600, 0))
    check(owner.change(now, Rate.Standard) && owner.open(now, 10, 1_200, 2))
    val due = bind(10)
    now += 1_200
    check(!due.click("One") && !due.click("Let the moment pass"))
    check(run.journal().takeLast(2) == listOf(Reveal(1, 4_700, false, false), Decision(10, 4_800, null)))
    check(run.history() == listOf(Edit(0, Rate.Standard), Edit(600, Rate.DoubleTime),
        Edit(1_200, Rate.Untimed), Edit(3_600, Rate.Standard)))
    check(heard == listOf("Length 8000", "Length 8000", "Length 8000", "Length 1200"))
}

private fun controllerTransfer(reader: Boolean, untimed: Boolean) {
    val boundary = if (reader) 1_200L else 600L
    val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
    val first = checkNotNull(run.restore(run.checkpoint(), 0))
    check(first.open(0, 5, 8_000) && first.change(200, if (untimed) Rate.Untimed else Rate.DoubleTime))
    val before = checkNotNull(first.fuse(boundary - 1, 5))
    val sheet = FuseChoice(listOf("A"), "Pass", FuseChoice.Position.SceneRowsTop, before.sample())
    val touch = sheet.bind(!reader)
    val row = sheet.rows.first()
    check(touch.down(1, row, before.sample()) == null)
    val heard = mutableListOf<String>()
    val old = visit(heard)
    val host = old.attach()
    host.caption(0, "B")
    host.span(0, "01:02", true)
    host.effect(0, Cut)
    val stale = host.fuse(0, before.prompt.initialMs, listOf("A"), { error("Stale sample") }) { error("Stale") }
    val saved = checkNotNull(first.pause(boundary - 1))
    touch.pause()
    host.pause()
    val now = 900_000L
    val owner = checkNotNull(run.restore(saved, now))
    check(owner.fuse(now, 5) == before)
    val fresh = checkNotNull(sheet.replace())
    val next = checkNotNull(old.replace { heard.add("New $it") })
    old.attach().caption(1, "Stale")
    check(!stale.click("A") && touch.up(1, row, before.sample()) == null)
    check(old.replace {} == null && sheet.replace() == null)
    finishTransfer(next, fresh, owner, now, reader, untimed)
    val result = run.journal().single() as Decision
    check(result == Decision(5, boundary, if (untimed) null else 0))
    check(owner.consume(result) && !owner.consume(result))
    check(heard == listOf("B", "Until 01:02", "Last minute", "End", "Length 8000", "New B"))
}

private fun finishTransfer(
    visit: StreamA11y, sheet: FuseChoice, owner: RealtimeRun.Host, start: Long, reader: Boolean, untimed: Boolean
) {
    var now = start
    val touch = sheet.bind(reader)
    val host = visit.attach()
    host.caption(0, "B")
    host.span(0, "01:02", true)
    host.effect(0, Cut)
    host.caption(1, "B")
    fun sample() = checkNotNull(owner.fuse(now, 5)).sample()
    val row = sheet.rows.first()
    check(touch.down(2, row, sample()) == null)
    val buttons = host.fuseAt(0, 8_000, listOf("A"), reader, { now }, { owner.prompt(it, 5)?.ageMs }) { at, option ->
        check(visit.replace {} == null)
        owner.choose(at, 5, option).also { if (it) touch.pause() }
    }
    val action = if (untimed) "Let the moment pass" else "A"
    check(!buttons.click(action))
    now++
    check(touch.up(2, row, sample()) == null)
    check(buttons.click(action) && !buttons.click(action) && sheet.rows.isEmpty())
    val done = checkNotNull(visit.replace { error("Repeated announcement") }).attach()
    check(done.fuse(0, 8_000, listOf("A"), { null }) { false }.isEmpty())
}

private fun lastMinuteReturn(rate: Rate, reader: Boolean, deferred: Boolean, option: Int?) {
    val run = RealtimeRun(120_000, StoryInstant(62), listOf(Cue(1, 30_000), Cue(2, 60_000), Cue(3, 62_000)))
    val clock = SpanClock(60, run, { a, b -> "$a $b" }, {})
    val heard = mutableListOf<String>()
    val first = checkNotNull(run.restore(run.checkpoint(), 0))
    val access = visit(heard)
    var host = access.attach()
    fun publish(owner: RealtimeRun.Host, now: Long) {
        check(owner.tick(now) && clock.sample(owner, run.checkpoint(), false))
        val label = checkNotNull(clock.label)
        host.span(0, label.end, label.time == "01:01")
        for (reveal in run.journal().filterIsInstance<Reveal>()) {
            host.caption(reveal.item - 1L, if (reveal.item == 1) "A" else "B")
        }
    }
    publish(first, 0)
    check(first.change(30_000, Rate.DoubleTime) && first.change(70_000, Rate.Extended))
    publish(first, 99_999)
    check(heard == listOf("Until 01:02", "A"))
    publish(first, 100_000)
    val prefix = listOf("Until 01:02", "A", "Last minute", "B")
    check(heard == prefix && first.open(100_000, 7, 8_000, 2))
    val gate = if (reader) 1_200L else 600L
    val age = gate - 1
    check(first.change(100_200, rate))
    var now = 100_000 + age
    val before = checkNotNull(first.fuse(now, 7))
    check(before.remainingUnits == 48_000 - 400 - (age - 200) * rate.units)
    val pass = "Let the moment pass"
    val labels = listOf("A", pass)
    fun bind(owner: RealtimeRun.Host, enabled: Boolean, names: List<String> = labels) =
        host.fuseAt(0, before.prompt.initialMs, names, enabled, { now }, { owner.prompt(it, 7)?.ageMs }) {
            at, option -> owner.choose(at, 7, option)
        }
    val stale = if (deferred) emptyList() else bind(first, !reader)
    val saved = checkNotNull(first.pause(now))
    val retired = host
    retired.pause()
    now += 600_000
    val resumed = mutableListOf<String>()
    host = checkNotNull(access.replace(resumed::add)).attach()
    check(bind(first, !reader).isEmpty() && stale.none { it.activate() })
    check(resumed.isEmpty() && run.checkpoint() === saved && !clock.sample(first, saved, false))
    val next = checkNotNull(run.restore(saved, now))
    check(next.fuse(now, 7) == before)
    publish(next, now)
    val cancelled = host.fuseAt(0, before.prompt.initialMs, listOf("A"), !reader, { now }, {
        host.dismiss()
        next.prompt(it, 7)?.ageMs
    }) { _, _ -> error("Dismissed") }
    check(cancelled.isEmpty() && resumed.isEmpty())
    // Reading the last option triggers a fresh binding with the current reader setting.
    lateinit var buttons: List<Button>
    val borrowed = object : AbstractList<String>() {
        override val size = labels.size
        override fun get(index: Int): String {
            if (index == lastIndex) buttons = bind(next, reader)
            return labels[index]
        }
    }
    check(bind(next, !reader, borrowed).isEmpty())
    check(buttons.map { it.name } == labels + pass)
    check(bind(first, !reader).isEmpty() && buttons.none { it.activate() })
    val length = listOf("Length 24000")
    check(heard == if (deferred) prefix else prefix + length)
    check(resumed == if (deferred) length else emptyList())
    now++
    val manual = rate == Rate.Untimed
    check(buttons[option ?: buttons.lastIndex].activate() && buttons.none { it.activate() })
    val decision = run.journal().filterIsInstance<Decision>().single()
    check(decision == Decision(7, 100_000 + gate, option))
    check(next.consume(decision) && !next.consume(decision))
    if (manual) check(next.letPass(now)) else now += 6_000
    retired.caption(2, "Stale")
    repeat(2) { publish(next, now) }
    check(heard == if (deferred) prefix else prefix + length)
    check(resumed == if (deferred) length + "B" else listOf("B"))
    val edits = listOf(Edit(0, Rate.Standard), Edit(30_000, Rate.DoubleTime), Edit(70_000, Rate.Extended))
    check(run.history() == if (rate == Rate.Extended) edits else edits + Edit(100_200, rate))
}

private fun confirmationReturn(pass: Boolean, timed: Boolean) {
    val first = RealtimeRun(60_000, StoryInstant(1), emptyList())
    var owner = checkNotNull(first.restore(first.checkpoint(), 0))
    check(owner.open(0, 7, 8_000, 2))
    check(owner.change(200, Rate.DoubleTime) && owner.change(700, Rate.Untimed))
    var now = 1_200L
    fun sample() = checkNotNull(owner.fuse(now, 7)).sample()
    val before = sample()
    val heard = mutableListOf<String>()
    val access = visit(heard)
    var host = access.attach()
    val skip = "Let the moment pass"
    val target = if (pass) skip else "B"
    val index = if (pass) 2 else 1
    var sheet = FuseChoice(listOf("A", if (timed) skip else "B"), skip, FuseChoice.Position.SheetTop, before)
    fun attach() = FusePresses(sheet, HoldTwin(2_000, { it }, { "Confirm $it" }), true, sample().ageMs)
    var controls = attach()
    fun bind(): List<Button> {
        check(controls.update(sample(), false) == null)
        val faces = controls.faces
        val buttons = host.fuseFaces(0, 8_000, faces.dropLast(1), faces.last(), { it.label },
            { Press(true, sample().ageMs) }) { face ->
            when (val exit = controls.update(sample(), false, face)) {
                null -> false
                FuseChoice.Exit.Timeout -> owner.choose(now, 7, null)
                is FuseChoice.Exit.Choose -> owner.choose(now, 7, exit.option)
            }
        }
        check(buttons.map { it.name } == faces.map { it.label })
        return buttons
    }
    check(!bind()[index].activate())
    val stale = bind()
    val saved = checkNotNull(owner.pause(now))
    host.pause()
    val slot = object : Handoff {
        var value: Snapshot? = null
        override fun publish(snapshot: Snapshot) = true.also { value = snapshot }
        override fun claim() = value.also { value = null }
    }
    check(first.handoff(saved, slot))
    val next = checkNotNull(RealtimeRun.resume(slot))
    now += 600_000
    owner = checkNotNull(next.restore(next.checkpoint(), now))
    check(sample() == before && before.remaining == 45_300L)
    check(next.history() == listOf(Edit(0, Rate.Standard), Edit(200, Rate.DoubleTime), Edit(700, Rate.Untimed)))
    host = checkNotNull(access.replace(heard::add)).attach()
    sheet = checkNotNull(sheet.replace())
    if (timed) {
        check(owner.change(now, Rate.Extended))
        check(next.history().last() == Edit(1_200, Rate.Extended) && next.history().size == 4)
        val touch = sheet.bind(reader = true)
        check(touch.update(sample()) == null && sheet.rows.size == 2)
        // The real last row and the semantics-only timeout deliberately share a label.
        class Target(val row: FuseChoice.Row?)
        val targets = sheet.rows.map { Target(it) } + Target(null)
        val twin = HoldTwin<Target>(2_000, { it }, { "Confirm $it" })
        fun timedButtons(): List<Button> {
            twin.refresh(targets, sample().ageMs, true) { it.row?.label ?: skip }
            val faces = twin.faces
            return host.fuseFaces(0, 8_000, faces.dropLast(1), faces.last(), { it.label },
                { Press(true, sample().ageMs) }) { face ->
                val current = sample()
                if (!twin.press(face, current.ageMs)) return@fuseFaces false
                val row = face.target.row
                if (row == null) {
                    owner.choose(now, 7, null).also { if (it) touch.pause() }
                } else {
                    val choice = sheet.tap(row, current.ageMs, current) as FuseChoice.Exit.Choose
                    owner.choose(now, 7, choice.option)
                }
            }
        }
        val fresh = timedButtons()
        check(fresh.map { it.name } == listOf("A", skip, skip) && !fresh[index].activate())
        val armed = timedButtons()
        check(armed.map { it.name } == stale.map { it.name } && armed[index].name == "Confirm $skip")
        check(stale.none { it.activate() } && fresh.none { it.activate() } && next.journal().isEmpty())
        check(armed[index].activate() && armed.none { it.activate() } && sheet.rows.isEmpty())
    } else {
        controls = attach()
        val fresh = bind()
        check(!fresh.click(target))
        lateinit var armed: List<Button>
        var replacing = false
        val pending = host.fuseAt(0, 8_000, controls.faces.dropLast(1).map { it.label }, true, { now }, {
            if (replacing) armed = bind()
            owner.prompt(it, 7)?.ageMs
        }, passLabel = controls.faces.last().label) { _, _ -> error("Superseded confirmation") }
        replacing = true
        check(!pending.click("Confirm $target"))
        check(stale.map { it.name } == armed.map { it.name })
        check(!stale.click("Confirm $target") && !fresh.click(target) && next.journal().isEmpty())
        check(armed.click("Confirm $target") && armed.none { it.activate() })
    }
    val decision = next.journal().single() as Decision
    check(decision == Decision(7, 1_200, if (pass) null else 1) && owner.consume(decision))
    check(!owner.consume(decision) && heard == listOf("Length 8000"))
}

private fun withdrawOnSpeech(channel: String, delivered: Boolean, rate: Rate, option: Int?) {
    val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(1, 8_000)))
    val director = StreamDirector(run)
    val first = checkNotNull(director.attach(0))
    check(first.open(0, 5, 8_000, 2))
    check(first.change(200, Rate.DoubleTime) && first.change(700, Rate.Untimed))
    var now = 1_199L
    val before = checkNotNull(first.fuse(now, 5))
    val history = listOf(Edit(0, Rate.Standard), Edit(200, Rate.DoubleTime), Edit(700, Rate.Untimed))
    val old = mutableListOf<String>()
    val live = mutableListOf<String>()
    lateinit var access: StreamA11y
    lateinit var host: StreamA11y.Host
    lateinit var next: StreamA11y
    var withdrawn = false
    fun withdraw() {
        if (withdrawn) return
        withdrawn = true
        host.pause()
        check(director.pause(first, now))
        next = checkNotNull(access.replace(live::add))
        check(director.replace(null, object : Handoff {
            lateinit var value: Snapshot
            override fun publish(snapshot: Snapshot): Boolean {
                check(snapshot.history == history && snapshot.activeMs == now && snapshot.events.isEmpty())
                value = snapshot
                return true
            }
            override fun claim() = value
        }))
    }
    fun words(name: String): String {
        if (name == channel && !delivered) withdraw()
        return name
    }
    access = StreamA11y("L", "P", { words("E") }, { words("S") }, "M", { words("F$it") }) {
        old += it
        if (it == channel && delivered) withdraw()
    }
    host = access.attach()
    val window = checkNotNull(host.window("X") { error("Retired window") })
    fun show(target: StreamA11y.Host, owner: RealtimeRun.Host): List<Button> {
        target.caption(0, "X")
        target.effect(0, Cut)
        target.span(0, "01:00", true)
        return target.fuseAt(0, before.prompt.initialMs, listOf("A", "P"), true, { now },
            { owner.prompt(it, 5)?.ageMs }) { at, choice -> owner.choose(at, 5, choice) }
    }
    check(show(host, first).isEmpty() && withdrawn && !window.activate())
    now += 600_000
    val owner = checkNotNull(director.attach(now))
    check(owner.fuse(now, 5) == before && owner.change(now, rate))
    val current = next.attach()
    val rows = show(current, owner)
    val expected = listOf("X", "E", "S", "M", "F8000")
    val split = expected.indexOf(channel) + if (delivered) 1 else 0
    check(old == expected.take(split) && live == expected.drop(split))
    check(rows.map { it.name } == listOf("A", "P", "P") && rows.none { it.activate() })
    now++
    check(!first.tick(now) && rows[option ?: rows.lastIndex].activate() && rows.none { it.activate() })
    check(director.takeDecision(owner, 5) == Decision(5, 1_200, option) && director.takeDecision(owner, 5) == null)
    check(!director.replace(owner, object : Handoff {
        override fun publish(snapshot: Snapshot): Boolean {
            val edits = if (rate == Rate.Untimed) history else history + Edit(1_199, rate)
            check(snapshot.history == edits && snapshot.events == listOf(Decision(5, 1_200, option)))
            check(snapshot.pendingCount == 0 && snapshot.question == null)
            return false
        }
        override fun claim() = error("Refused publication")
    }))
    host.caption(1, "Late")
    current.caption(1, "X")
    check(old == expected.take(split) && live == expected.drop(split) + "X")
}

private fun delayedSpeech(drainFirst: Boolean) {
    val queue = StreamA11y.PoliteQueue()
    val visit = StreamA11y("L", "P", { "E" }, { it }, "M", { "F$it" }, queue)
    val sent = mutableListOf<String>()
    val tickets = mutableListOf<StreamA11y.PoliteQueue.Ticket>()
    val old = queue.attach { words, ticket ->
        sent += "A$words"
        tickets += ticket
    }
    val first = visit.attach()
    first.caption(0, "X")
    first.effect(0, Cut)
    first.pause()
    old.pause()
    val current = checkNotNull(visit.replace(queue)).attach()
    current.effect(0, Cut)
    current.caption(1, "X")
    current.fuse(0, 8000, listOf("A"), { null }) { false }
    val initial = tickets.single()
    repeat(2) { if (drainFirst) initial.drained() else initial.terminal() }
    val fresh = queue.attach { words, ticket ->
        sent += "B$words"
        tickets += ticket
    }
    old.pause()
    check(sent == listOf("AX"))
    if (drainFirst) initial.terminal() else initial.drained()
    initial.terminal()
    initial.drained()
    check(sent == listOf("AX", "BE"))
    tickets[1].terminal()
    check(sent.size == 2)
    tickets[1].drained()
    fresh.pause()
    check(sent == listOf("AX", "BE", "BX"))
    tickets[2].drained()
    tickets[2].terminal()
    check(sent.size == 3)
    repeat(4096) { current.caption(it + 2L, it.toString()) }
    var count = 0
    queue.attach { words, ticket ->
        check(words == if (count == 0) "F8000" else (count - 1).toString())
        count++
        ticket.terminal()
        ticket.drained()
    }
    check(count == 4097)
}

private fun retireSpeech(drainFirst: Boolean, interrupted: Boolean, rate: Rate) {
    val director = StreamDirector(RealtimeRun(60_000, StoryInstant(1), emptyList()))
    val first = checkNotNull(director.attach(0))
    check(first.open(0, 5, 8_000, 2))
    check(first.change(200, Rate.DoubleTime) && first.change(700, Rate.Untimed))
    val before = checkNotNull(first.fuse(1_199, 5))
    check(before.remainingUnits == 45_300L && director.pause(first, 1_199))
    val saved = checkNotNull(director.projectionSample())
    val old = StreamA11y.PoliteQueue()
    val posted = mutableListOf<String>()
    lateinit var initial: StreamA11y.PoliteQueue.Ticket
    val prior = old.attach { words, ticket ->
        posted += "A$words"
        initial = ticket
    }
    val stale = prior.warning("X")
    old("retired")
    old("X")
    val next = checkNotNull(old.nextVisit())
    old.attach { _, _ -> error("Retired") }
    old("late")
    check(old.nextVisit() == null)
    val tickets = mutableListOf<StreamA11y.PoliteQueue.Ticket>()
    fun mount() = next.attach { words, ticket ->
        posted += "B$words"
        tickets += ticket
    }
    val replaced = mount().warning("X")
    val current = mount()
    val resume = current.warning("X")
    if (drainFirst) initial.drained() else initial.terminal()
    check(posted == listOf("AX") && !stale() && !replaced() && !resume())
    if (drainFirst) initial.terminal() else initial.drained()
    initial.finished()
    val ticket = tickets.single()
    check(posted == listOf("AX", "BX") && !resume())
    fun terminal() {
        if (interrupted) ticket.terminal() else ticket.finished()
    }
    if (drainFirst) ticket.drained() else terminal()
    check(!resume())
    if (drainFirst) terminal() else ticket.drained()
    ticket.finished()
    val proceed = if (!interrupted) resume else {
        check(!resume())
        current.warning("X").also {
            check(tickets.size == 2 && !it())
            tickets.last().finished()
            check(!it())
            tickets.last().drained()
        }
    }
    check(!stale() && !replaced() && director.projectionSample() === saved)
    check(proceed() && !proceed())
    val owner = checkNotNull(director.attach(601_199))
    check(owner.fuse(601_199, 5) == before && owner.change(601_199, rate))
    check(!first.tick(601_200) && owner.choose(601_200, 5, 1))
    check(director.takeDecision(owner, 5) == Decision(5, 1_200, 1) && director.takeDecision(owner, 5) == null)
    check(!director.replace(owner, object : Handoff {
        override fun publish(snapshot: Snapshot): Boolean {
            val edits = listOf(Edit(0, Rate.Standard), Edit(200, Rate.DoubleTime), Edit(700, Rate.Untimed))
            check(snapshot.history == if (rate == Rate.Untimed) edits else edits + Edit(1_199, rate))
            return false
        }
        override fun claim() = error("Refused")
    }))
}

private fun rapidAttach() {
    val queue = StreamA11y.PoliteQueue()
    queue("X")
    queue("X")
    val posted = mutableListOf<String>()
    lateinit var current: StreamA11y.PoliteQueue.Surface
    val old = queue.attach { words, ticket ->
        posted += "A$words"
        ticket.surface.pause()
        ticket.finished()
        ticket.drained()
        current = queue.attach { fresh, active ->
            posted += "B$fresh"
            active.terminal()
            active.drained()
        }
    }
    old.pause()
    queue("Y")
    current.pause()
    check(posted == listOf("AX", "BX", "BY"))
}

private fun guardedReturn(drainFirst: Boolean, reader: Boolean, rate: Rate) {
    val director = StreamDirector(RealtimeRun(60_000, StoryInstant(1), emptyList()))
    val first = checkNotNull(director.attach(0))
    if (reader) check(first.open(0, 5, 8_000, 2))
    check(first.change(200, Rate.DoubleTime))
    if (!reader) check(first.open(600, 5, 8_000, 2))
    check(first.change(700, Rate.Untimed))
    val before = checkNotNull(first.fuse(1_199, 5))
    check(before.remainingUnits == if (reader) 45_300L else 47_700L)
    check(before.prompt.ageMs == if (reader) 1_199L else 599L)
    check(director.pause(first, 1_199))
    val edits = listOf(Edit(0, Rate.Standard), Edit(200, Rate.DoubleTime), Edit(700, Rate.Untimed))
    val queue = StreamA11y.PoliteQueue()
    lateinit var ticket: StreamA11y.PoliteQueue.Ticket
    lateinit var stale: () -> Boolean
    lateinit var current: StreamA11y.PoliteQueue.Surface
    lateinit var denied: () -> Boolean
    var offers = 0
    val results = mutableListOf<Boolean>()
    val old = queue.attach { words, active ->
        if (words == "prefix") ticket = active else {
            if (drainFirst) active.drained()
            active.finished()
            if (!drainFirst) active.drained()
            check(!stale())
            active.surface.pause()
            check(director.replace(null, object : Handoff {
                lateinit var value: Snapshot
                override fun publish(snapshot: Snapshot): Boolean {
                    check(snapshot.history == edits && snapshot.activeMs == 1_199L && snapshot.events.isEmpty())
                    value = snapshot
                    return true
                }
                override fun claim() = value
            }))
            current = queue.attachChecked { label, next ->
                check(label == "X")
                ticket = next
                ++offers != 1
            }
            denied = current.warning("X") { results += it }
        }
    }
    queue("prefix")
    stale = old.warning("X")
    ticket.terminal()
    ticket.drained()
    check(offers == 1 && !denied() && !stale() && results == listOf(false))
    val saved = checkNotNull(director.projectionSample())
    val refused = ticket
    val ambiguous = current.warning("X")
    refused.finished()
    refused.drained()
    check(offers == 2 && !ambiguous())
    if (drainFirst) ticket.drained() else ticket.terminal()
    check(!ambiguous())
    if (drainFirst) ticket.terminal() else ticket.drained()
    repeat(2) { ticket.finished() }
    check(!ambiguous())
    val withdrawn = current.warning("X")
    ticket.finished()
    ticket.drained()
    current.pause()
    check(!withdrawn())
    val failed = queue.attachChecked { _, active ->
        ticket = active
        if (drainFirst) active.drained() else active.terminal()
        throw IOException("after enqueue")
    }.warning("X") { results += it }
    val uncertain = ticket
    var starts = 0
    val fresh = queue.attachChecked { _, active ->
        starts++
        active.finished()
        active.drained()
        true
    }.warning("X") { results += it }
    refused.terminal()
    refused.drained()
    check(starts == 0 && !failed() && !fresh() && director.projectionSample() === saved)
    check(results == listOf(false))
    if (drainFirst) uncertain.terminal() else uncertain.drained()
    uncertain.finished()
    uncertain.drained()
    check(starts == 1 && !failed() && results == listOf(false, false, true))
    old.pause()
    check(!withdrawn() && !ambiguous() && !denied() && !stale())
    var now = 601_199L
    check(!first.tick(now) && director.projectionSample() === saved && saved.activeMs == 1_199L)
    check(fresh() && !fresh())
    val owner = checkNotNull(director.attach(now))
    check(owner.fuse(now, 5) == before && owner.change(now, rate))
    val access = StreamA11y("L", "P", { "E" }, { it }, "M", { "F" }, {})
    fun bind(target: StreamA11y.Host, enabled: Boolean) = target.fuseAt(
        0, before.prompt.initialMs, listOf("X", "X"), enabled, { now }, { at -> owner.prompt(at, 5)?.ageMs },
    ) { at, option -> owner.choose(at, 5, option) }
    val prior = bind(access.attach(), !reader)
    val rows = bind(checkNotNull(access.replace {}).attach(), reader)
    check(prior.size == 3 && prior.none { it.activate() } && rows.none { it.activate() })
    now++
    check(rows[1].activate() && rows.none { it.activate() })
    check(director.takeDecision(owner, 5) == Decision(5, 1_200, 1) && director.takeDecision(owner, 5) == null)
    check(!director.replace(owner, object : Handoff {
        override fun publish(snapshot: Snapshot): Boolean {
            check(snapshot.history == if (rate == Rate.Untimed) edits else edits + Edit(1_199, rate))
            return false
        }
        override fun claim() = error("Refused")
    }))
}

private fun deniedCaption() {
    val queue = StreamA11y.PoliteQueue()
    val heard = mutableListOf<String>()
    queue("A")
    queue("B")
    queue.attachChecked { words, _ ->
        check(words == "A")
        try {
            throw IOException("before enqueue")
        } catch (_: IOException) {
            false
        }
    }
    queue("C")
    queue.attach { words, ticket ->
        heard += words
        ticket.finished()
        ticket.drained()
    }
    check(heard == listOf("A", "B", "C"))
}

private fun uncertainCaption(failure: Exception) {
    val queue = StreamA11y.PoliteQueue()
    val posted = mutableListOf<String>()
    lateinit var queued: StreamA11y.PoliteQueue.Ticket
    queue.attach { words, ticket ->
        posted += words
        queued = ticket
        throw failure
    }
    val thrown = runCatching { queue("A") }.exceptionOrNull()
    check(thrown === if (failure is IOException) null else failure)
    queue("B")
    queue.attach { words, ticket ->
        posted += words
        ticket.finished()
        ticket.drained()
    }
    queued.terminal()
    check(posted == listOf("A"))
    queued.drained()
    check(posted == listOf("A", "B"))
}

private fun cancelAfterReplacement(failure: Exception, drainFirst: Boolean) {
    val queue = StreamA11y.PoliteQueue()
    lateinit var prefix: StreamA11y.PoliteQueue.Ticket
    lateinit var fresh: () -> Boolean
    var starts = 0
    val old = queue.attach { words, ticket ->
        if (words == "prefix") prefix = ticket else {
            fresh = queue.attach { _, next ->
                starts++
                next.finished()
                next.drained()
            }.warning("X")
            if (drainFirst) ticket.drained()
            ticket.finished()
            if (!drainFirst) ticket.drained()
            throw failure
        }
    }
    queue("prefix")
    val stale = old.warning("X")
    prefix.finished()
    check(runCatching { prefix.drained() }.exceptionOrNull() === failure)
    check(starts == 1 && !stale() && fresh() && !fresh())
}

private fun revokeOffer(replace: Boolean, inline: Boolean) {
    val queue = StreamA11y.PoliteQueue()
    lateinit var ticket: StreamA11y.PoliteQueue.Ticket
    val first = queue.attach { _, active -> ticket = active }
    val results = mutableListOf<Boolean>()
    lateinit var old: () -> Boolean
    lateinit var fresh: () -> Boolean
    var revoked = 0
    fun withdraw() {
        if (replace) queue.attach { _, _ -> error("Replaced inline") } else first.pause()
    }
    old = first.warning("X", revoke = {
        check(!old() && results == listOf(true))
        revoked++
        fresh = queue.attach { _, next ->
            next.drained()
            next.finished()
        }.warning("X", revoke = { error("Already spent") }) { results += it }
    }) {
        results += it
        if (inline) withdraw()
    }
    ticket.finished()
    check(!old() && results.isEmpty())
    ticket.drained()
    if (!inline) withdraw()
    ticket.finished()
    ticket.drained()
    first.pause()
    check(!old() && fresh() && !fresh())
    checkNotNull(queue.nextVisit())
    check(revoked == 1 && results == listOf(true, true))
}

private fun supersededNotice(depart: Boolean) {
    val queue = StreamA11y.PoliteQueue()
    lateinit var prefix: StreamA11y.PoliteQueue.Ticket
    val first = queue.attach { _, ticket -> prefix = ticket }
    queue("prefix")
    val results = mutableListOf<Boolean>()
    lateinit var retry: () -> Boolean
    val stale = first.warning("X", revoke = { error("Unissued") }) { completed ->
        results += completed
        val replacement = queue.attach { words, ticket ->
            check(words == "X")
            ticket.finished()
            ticket.drained()
        }
        retry = replacement.warning("X") { results += it }
    }
    if (depart) checkNotNull(queue.nextVisit()) else queue.attach { _, _ -> error("Replaced inline") }
    val expected = if (depart) listOf(false, false) else listOf(false)
    check(results == expected && !stale() && !retry())
    prefix.terminal()
    check(results == expected && !retry())
    prefix.drained()
    check(results == if (depart) expected else expected + true)
    check(!stale() && retry() == !depart && !retry())
}

fun main() {
    for (replace in listOf(false, true)) for (inline in listOf(false, true)) revokeOffer(replace, inline)
    println("P33.23 JVM 4 revoked offers with inline rebind during or after settlement")
    supersededNotice(false)
    supersededNotice(true)
    println("P33.23 JVM 2 queued notices released once with inline rebind on replacement or departure")
    deniedCaption()
    uncertainCaption(IOException())
    uncertainCaption(CancellationException())
    uncertainCaption(InterruptedException())
    for (drain in listOf(false, true)) {
        cancelAfterReplacement(CancellationException(), drain)
        cancelAfterReplacement(InterruptedException(), drain)
    }
    println("P33.23 JVM 4 inline replacements before cancellation or interruption, both drain orders")
    for (drain in listOf(false, true)) for (reader in listOf(false, true)) {
        for (rate in Rate.entries) guardedReturn(drain, reader, rate)
    }
    println("P33.23 JVM 16 guarded returns after throw, 2 reader changes, 4 rates, 2 cut orders, 1 refusal, 3 throws")
    rapidAttach()
    for (drain in listOf(false, true)) for (cut in listOf(false, true)) {
        for (rate in Rate.entries) retireSpeech(drain, cut, rate)
    }
    println("P33.23 JVM 16 visit changes with fresh Continue and exact speed history, 1 inline reattach")
    delayedSpeech(false)
    delayedSpeech(true)
    println("P33.23 JVM 2 delayed drain orders, 4097 inline deliveries each")
    for (channel in listOf("E", "S", "F8000")) for (delivered in listOf(false, true)) {
        for (rate in Rate.entries) for (option in listOf(1, null)) withdrawOnSpeech(channel, delivered, rate, option)
    }
    println("P33.23 JVM 48 withdrawals during formatting or inline delivery, 4 rates, option or pass")
    for (timed in listOf(false, true)) {
        confirmationReturn(pass = true, timed)
        confirmationReturn(pass = false, timed)
    }
    editedFuseOnReturn()
    directorActionsOnReturn()
    miniEvening()
    oldInputsAndFreshOccurrences()
    for (reader in listOf(false, true)) for (untimed in listOf(false, true)) controllerTransfer(reader, untimed)
    for (rate in Rate.entries) for (reader in listOf(false, true)) {
        for (option in listOf(1, null)) {
            lastMinuteReturn(rate, reader, deferred = true, option)
            lastMinuteReturn(rate, reader, deferred = false, option)
        }
    }
    println("P33.23 JVM 4 scenarios, 4 controller returns, 32 last-minute returns, 4 confirmation returns, 600/1200 ms")
}

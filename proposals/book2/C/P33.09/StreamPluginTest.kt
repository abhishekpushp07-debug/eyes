package studio.apps.stream

import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage.Idle
import studio.apps.stream.page.StreamPage.Live
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.engine.session.*
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.script.model.AppId
import studio.script.compiler.bind.StreamClose
import studio.script.compiler.bind.StreamStep
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindStream
import studio.script.compiler.bind.report
import studio.script.compiler.sem.EventGrammar
import studio.script.model.AppDef
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.StreamEffect.*
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*

fun main() {
    lateNotice()
    selectedCheckpoint()
    pendingAndOpen()
    pendingCaptionTimeout()
    captionTransfer()
    handoffBoundaries()
    pathBoundaries()
    restoredVisit()
    val app = AppId("a")
    val other = AppId("b")
    val notice = Opening(app, "s")
    val plugin = StreamPlugin(app, "label", "icon", "A", "L", "I", Stage.Still("img"))
    val idle = Idle("A", "I")
    check(plugin.kind == "stream" && plugin.label == "label" && plugin.iconKey == "icon")
    check(plugin.page(other, null) == null && plugin.page(app, null) == idle)
    val selector = StreamSelector(StreamDef("s", app, listOf(
        StreamCue(0, Open), StreamCue(1, Caption), StreamCue(1, Reaction), StreamCue(1, Count), StreamCue(2, End)
    ))) { i ->
        when (i) {
            0 -> StreamSource(listOf("N"), "T", "A")
            1 -> StreamSource(listOf("X", "Y", "Z"), count = IndexedValue(2, 0L), reaction = IndexedValue(1, "+"))
            else -> StreamSource(emptyList())
        }
    }
    val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 3), Cue(2, 6)))
    fun snapshot(beats: Int): OnAir<AppId>? {
        val reveals = run.journal().filterIsInstance<Reveal>().map {
            StreamReveal(it.item, when (it.item) { 0 -> 1; 1 -> beats; else -> 0 }, it.activeMs)
        }
        val live = selector.project(StreamPrefix(reveals)) as? StreamProjection.Live ?: return null
        return OnAir(notice, live.app, live.id, live.title, live.account, live.viewers,
            live.caption, live.reactions, live.effect)
    }
    fun page(beats: Int) = plugin.page(app, snapshot(beats), notice)
    check(page(0) == idle)
    val first = checkNotNull(run.restore(run.checkpoint(), 0))
    check(first.change(1, Rate.DoubleTime))
    check((page(0) as Live).narration.isEmpty())
    val saved = checkNotNull(first.pause(5))
    val before = page(1) as Live
    check(before.narration == listOf("X") && before.edgeReaction == null && before.viewers == null)
    val next = checkNotNull(run.restore(saved, 600_005))
    check(!first.tick(600_010) && page(1) == before)
    check(next.change(600_005, Rate.Extended))
    check(run.history() == listOf(Edit(0, Rate.Standard), Edit(1, Rate.DoubleTime), Edit(5, Rate.Extended)))
    val two = page(2) as Live
    check(two.narration == listOf("X", "Y") && two.edgeReaction == "+" && two.viewers == null)
    val all = checkNotNull(snapshot(3))
    check((page(3) as Live).viewers == 0L && page(4) == idle)
    check(plugin.page(app, all.copy(opening = Opening(app, "s")), notice) == idle)
    check(plugin.page(app, all.copy(id = "s2"), notice) == idle)
    check(plugin.page(app, all.copy(app = other), notice) == idle)
    check(plugin.page(app, all.copy(account = "B"), notice) == idle)
    check(plugin.page(app, all, Opening(other, "s")) == null)
    check(plugin.page(app, all.copy(viewers = -1L)) == idle)
    val mutable = mutableListOf("M")
    val captured = plugin.page(app, all.copy(caption = mutable)) as Live
    mutable.clear()
    check(captured.narration == listOf("M"))
    check(runCatching { (captured.narration as MutableList<String>).clear() }.isFailure)
    check(next.tick(600_013) && page(3) is Live)
    check(next.tick(600_014) && page(3) == idle)
    println("P33.09 synthetic notice, three beat boundaries, stale routes, two rate edits and paused return")
}

private fun selectedCheckpoint() {
    val app = AppId("a")
    val definition = StreamDef("s", app, listOf(StreamCue(0, Open), StreamCue(1, Caption), StreamCue(2, End)))
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    for (paused in listOf(false, true)) {
        var read: (() -> Unit)? = null
        val selector = StreamSelector(definition) {
            when (it) {
                0 -> StreamSource(listOf("N"), "T", "A")
                1 -> {
                    read?.invoke()
                    StreamSource(listOf("X", "Y"))
                }
                else -> StreamSource(emptyList())
            }
        }
        val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2), Cue(2, 3)))
        val visit = StreamVisit(selector, run)
        val first = checkNotNull(visit.attach(0))
        check(first.change(2, Rate.DoubleTime) && visit.reveal(first, 1, 1) && first.tick(3))
        val original = plugin.page(app, visit.current(), visit.opening) as Live
        check(original.narration == listOf("X"))
        if (paused) check(visit.pause(first, 3))
        lateinit var owner: Host
        val pages = mutableListOf<Live>()
        fun deliver() {
            val current = visit.current() ?: return
            pages.add(plugin.page(app, current, visit.opening) as Live)
        }
        read = {
            read = null
            if (!paused) check(visit.pause(first, 3))
            owner = checkNotNull(visit.attach(600_003))
            check(owner.change(600_003, Rate.Extended) && owner.change(600_003, Rate.DoubleTime))
            check(!owner.tick(600_002) && !first.tick(600_004))
            deliver()
        }
        deliver()
        check(pages == listOf(original) && !visit.reveal(first, 1, 2))
        check(visit.finishEpisode(owner, 600_003) && visit.state() == StreamProjection.Ended("s", 3L))
        val next = StreamDirector(run)
        read = {
            read = null
            val replacement = checkNotNull(next.attach(10))
            check(replacement.change(10, Rate.Extended) && replacement.change(10, Rate.DoubleTime))
            check(!replacement.tick(9))
        }
        check(visit.state() == StreamProjection.None && read == null)
        check(visit.state() == StreamProjection.None) { "Ended visit adopted a replacement checkpoint" }
    }
    println("P33.09 2 interrupted reads, 2 current pages, 2 final checkpoints isolated after inverse edits")
}

private fun pathBoundaries() {
    val app = AppId("a")
    val apps = listOf(AppDef(app, "stream", "F"))
    val event = EventGrammar(apps).classify("F · T A")
    val ops = listOf(
        Op.Sys(SysEvent(event.kind, event.fields)), Op.Narrate(listOf("X")),
        Op.Say(ContactId("c"), Body.Text("6 viewers")), Op.Scene(PlaceId("p"), emptyList()),
        Op.Scene(PlaceId("q"), listOf("B", "chat \"☆\"", "0 viewers", "C")), Op.Narrate(listOf("Y"))
    )
    val words = StreamWords("viewers", "chat")
    val bound = bindStream("s", app, apps, ops, words, 0, setOf(1, 5),
        mapOf(2 to listOf(LightsDown), 4 to listOf(WhiteOut)), 4).getOrThrow()
    val selector = checkNotNull(bound.selector(apps, ops, words, 0..0, 2..2))
    fun route(close: StreamClose?, vararg items: Int): StreamVisit {
        val schedule = items.map { Cue(it, minOf(it + 1L, 4L)) }
        val path = bound.report(schedule.map { StreamStep(it.item, it.dueMs, away = it.item == 3) })
        check(path?.close == close)
        val away = path?.takeIf { it.close == StreamClose.Away }?.at?.item
        return StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1), schedule), away)
    }
    val slot = object : Handoff {
        private var stored: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            check(stored == null)
            stored = snapshot
            return true
        }
        override fun claim() = stored.also { stored = null }
    }
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    val explicit = route(StreamClose.Explicit, 0, 1, 2, 3, 4)
    fun page() = plugin.page(app, explicit.current(), explicit.opening) as Live
    val first = checkNotNull(explicit.attach(0))
    check(first.tick(3) && explicit.reveal(first, 1, 1))
    check(page().narration == listOf("X") && page().viewers == null && page().effect == null)
    check(!explicit.reveal(first, 2, 2) && explicit.reveal(first, 2, 1))
    check(page().viewers == 6L && page().effect == LightsDown)
    check(first.change(3, Rate.DoubleTime) && explicit.pause(first, 4))
    val second = checkNotNull(explicit.attach(600_004))
    check(second.change(600_004, Rate.Extended) && second.tick(600_005))
    check(!explicit.reveal(second, 4, 1) && second.tick(600_006))
    check(!explicit.reveal(second, 3, 1) && explicit.reveal(second, 4, 1))
    val saved = page()
    check(saved.narration == listOf("X") && saved.viewers == 6L && saved.edgeReaction == null)
    check(saved.effect == WhiteOut && explicit.replace(second, slot))
    val owner = checkNotNull(explicit.attach(20))
    check(page() == saved && !explicit.finishEpisode(second, 600_007) && !explicit.reveal(second, 4, 2))
    check(!explicit.reveal(owner, 4, 2, inScene = true) && explicit.reveal(owner, 4, 2))
    check(page().edgeReaction == "☆" && page().viewers == 6L && page().narration == listOf("X"))
    check(!explicit.reveal(owner, 4, 1) && explicit.reveal(owner, 4, 3) && page().viewers == 0L)
    check(!explicit.reveal(owner, 4, 5) && explicit.reveal(owner, 4, 4))
    check(explicit.state() == StreamProjection.Ended("s", 6L) && explicit.current() == null)

    val away = route(StreamClose.Away, 0, 1, 2, 3, 5)
    val a = checkNotNull(away.attach(0))
    check(a.change(3, Rate.Untimed) && away.reveal(a, 1, 1) && away.current() != null)
    check(a.letPass(5) && !away.reveal(a, 5, 1) && away.state() == StreamProjection.Ended("s", 5L))
    check(away.replace(a, slot))
    val b = checkNotNull(away.attach(0))
    check(away.finishEpisode(b, 7) && away.state() == StreamProjection.Ended("s", 5L))
    check(plugin.page(app, away.current(), away.opening) == Idle("A", "-"))

    val episode = route(StreamClose.Episode, 0, 1, 2)
    val active = checkNotNull(episode.attach(0))
    check(episode.pause(active, 3) && !episode.finishEpisode(active, 30) && episode.current() != null)
    val resumed = checkNotNull(episode.attach(600_003))
    check(!episode.finishEpisode(resumed, 1) && episode.finishEpisode(resumed, 600_009))
    check(episode.state() == StreamProjection.Ended("s", 9L))
    check(episode.attach(0) == null && !episode.replace(null, slot) && !episode.finishEpisode(resumed, 600_010))
    val absent = route(null, 1, 3, 5)
    check(absent.finishEpisode(checkNotNull(absent.attach(0)), 5) && absent.state() == StreamProjection.None)
    println("P33.09 typed Say and Scene, 4 path reports, ends at 6/5/9 active ms or absent, grouped untimed return")
}

private fun restoredVisit() {
    val app = AppId("a")
    val apps = listOf(AppDef(app, "stream", "F"))
    val event = EventGrammar(apps).classify("F · T A")
    val ops = listOf(Op.Sys(SysEvent(event.kind, event.fields)),
        Op.Narrate(listOf("X", "chat \"☆\"", "0 viewers")), Op.Hold(0))
    val words = StreamWords("viewers", "chat")
    val bound = bindStream("s", app, apps, ops, words, 0, setOf(1), emptyMap(), 2).getOrThrow()
    val selector = checkNotNull(bound.selector(apps, ops, words, 0..0, 2..2))
    fun fresh() = StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1),
        listOf(Cue(0, 1), Cue(1, 2), Cue(2, 4)), Rate.Extended))
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    val visit = fresh()
    val notice = visit.opening
    fun page() = plugin.page(app, visit.current(), notice) as Live
    val first = checkNotNull(visit.attach(0))
    check(!visit.reveal(first, 1, 1))
    check(first.change(4, Rate.DoubleTime) && visit.pause(first, 5))
    val second = checkNotNull(visit.attach(600_005))
    check(page().narration.isEmpty() && !first.tick(600_005))
    check(second.change(600_005, Rate.Extended) && second.tick(600_006))
    check(visit.reveal(second, 1, 1))
    val hidden = page()
    check(hidden.narration == listOf("X") && hidden.edgeReaction == null && hidden.viewers == null)
    val slot = object : Handoff {
        var state: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            check(snapshot.progressUnits == 13L && snapshot.activeMs == 6L)
            check(snapshot.history == listOf(Edit(0, Rate.Extended), Edit(4, Rate.DoubleTime), Edit(5, Rate.Extended)))
            state = snapshot.copy()
            return true
        }
        override fun claim() = state.also { state = null }
    }
    check(visit.replace(second, slot) && slot.claim() == null && !second.tick(600_007))
    val owner = checkNotNull(visit.attach(50))
    check(page() == hidden && !visit.reveal(second, 1, 2))
    check(!visit.reveal(owner, 1, 4) && !visit.reveal(owner, 1, 0) && page() == hidden)
    check(visit.reveal(owner, 1, 2) && page().edgeReaction == "☆" && page().viewers == null)
    check(visit.reveal(owner, 1, 3) && page().viewers == 0L)
    check(owner.tick(55) && page().viewers == 0L)
    check(owner.tick(56) && visit.current() == null)
    check(visit.close(owner, 56) && visit.attach(57) == null)
    val other = fresh()
    val next = checkNotNull(other.attach(200))
    check(next.tick(206) && other.reveal(next, 1, 3, inScene = true))
    check(plugin.page(app, other.current(), notice) == Idle("A", "-"))
    check(plugin.page(app, other.current(), other.opening) == hidden.copy(narration = emptyList()))
    val last = bindStream("s", app, apps, ops, words, 0, setOf(1), emptyMap(), 1).getOrThrow()
    val terminal = StreamVisit(checkNotNull(last.selector(apps, ops, words, 0..0, 2..2)),
        RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2))))
    val finalHost = checkNotNull(terminal.attach(0))
    check(finalHost.tick(2) && terminal.reveal(finalHost, 1, 2) && terminal.current() != null)
    check(!terminal.reveal(finalHost, 1, 4) && terminal.reveal(finalHost, 1, 3) && terminal.current() == null)
    check(!terminal.reveal(finalHost, 1, 3))
    println("P33.09 typed stream, 600 s pause, two edits, replacement at 13 sixths, stale host and path rejected")
}

private enum class Claim { Exact, Missing, LostEdit }

private fun pendingAndOpen() {
    val app = AppId("a")
    var onCaption: (() -> Unit)? = null
    val selector = StreamSelector(StreamDef("s", app, listOf(
        StreamCue(0, Open), StreamCue(1, Caption), StreamCue(2, Caption)
    ))) {
        when (it) {
            0 -> StreamSource(listOf("N"), "T", "A")
            1 -> {
                onCaption?.invoke()
                StreamSource(listOf("X", "+"))
            }
            else -> StreamSource(listOf("Y", "Z"))
        }
    }
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    for (choice in listOf(null, 2)) {
        val duration = if (choice == null) 4L else 5L
        fun play(reply: Claim? = null, paused: Boolean = false): Snapshot? {
            val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2), Cue(2, 6)))
            val visit = StreamVisit(selector, run)
            val notice = visit.opening
            fun page() = plugin.page(app, visit.current(), notice) as Live
            val first = checkNotNull(visit.attach(0))
            check(first.open(0, 7, 2) && first.tick(2) && visit.reveal(first, 1, 1))
            check(first.open(2, 8, 3, 2) && first.choose(2, 8, 1))
            check(visit.takeDecision(first, 7) == Decision(7, 2, null))
            check(first.open(2, 9, duration, 3) && first.change(3, Rate.DoubleTime) && first.change(4, Rate.Extended))
            val prefix = page()
            check(prefix.narration == listOf("X") && first.change(5, Rate.DoubleTime))
            val slot = object : Handoff {
                lateinit var last: Snapshot
                var accept = false
                var claims = 0
                override fun publish(snapshot: Snapshot): Boolean {
                    last = snapshot
                    return accept
                }
                override fun claim(): Snapshot? {
                    check(accept && ++claims == 1)
                    accept = false
                    return when (checkNotNull(reply)) {
                        Claim.Exact -> last.copy(question = last.question?.copy())
                        Claim.Missing -> null
                        Claim.LostEdit -> last.copy(history = last.history.dropLast(2))
                    }
                }
            }
            val now = if (reply == null) 5L else 600_005L
            val host = if (reply == null) {
                check(first.change(5, Rate.Extended))
                first
            } else {
                if (!paused) check(!visit.replace(first, slot) && page() == prefix)
                check(visit.pause(first, 5) && !visit.replace(null, slot))
                val saved = slot.last
                check(saved.pendingCount == 1 && saved.progressUnits == 23L && saved.activeMs == 5L)
                check(saved.question == Question(9, 2, 12, 12 + duration * 6, duration, 3))
                check(saved.history == listOf(Edit(0, Rate.Standard), Edit(3, Rate.DoubleTime),
                    Edit(4, Rate.Extended), Edit(5, Rate.DoubleTime)))
                check(page() == prefix && !first.choose(5, 9, 0) && slot.claims == 0)
                val owner = checkNotNull(visit.attach(0))
                check(owner.change(0, Rate.Extended))
                var reads = 0
                onCaption = {
                    // Interrupt validation of the proposed suffix, after validating the prior prefix.
                    if (++reads == 2) {
                        onCaption = null
                        if (paused) check(visit.pause(owner, 0))
                        slot.accept = true
                        check(visit.replace(if (paused) null else owner, slot) == (reply == Claim.Exact))
                    }
                }
                check(!visit.reveal(owner, 1, 2) && reads == 2 && slot.claims == 1)
                check(slot.last == saved.copy(history = saved.history + Edit(5, Rate.Extended)))
                for (stale in listOf(first, owner)) {
                    check(!visit.pause(stale, 6) && !stale.choose(6, 9, 0) && visit.takeDecision(stale, 8) == null)
                    check(!visit.reveal(stale, 1, 2) && !stale.tick(now))
                }
                if (reply != Claim.Exact) {
                    check(visit.current() == null && visit.attach(now) == null && !visit.replace(null, slot))
                    return null
                }
                checkNotNull(visit.attach(now))
            }
            check(page() == prefix && visit.takeDecision(host, 7) == null && !host.open(now, 8))
            onCaption = {
                onCaption = null
                check(!visit.reveal(host, 1, 1)) { "Duplicate beat replaced the visible prefix" }
            }
            check(visit.reveal(host, 1, 2) && !visit.reveal(host, 1, 2))
            val before = page()
            check(before == prefix.copy(narration = listOf("X", "+")))
            check(host.fuse(now, 9)?.remainingUnits == duration * 6 - 11)
            check(host.change(now + 1, Rate.Standard) && host.change(now + 2, Rate.Extended))
            check(host.fuse(now + 4, 9)?.remainingUnits == duration * 6 - 23)
            check(!visit.reveal(host, 2, 1) && page() == before)
            check(host.choose(now + 5, 9, 2) == (choice != null))
            if (reply != null) check(!visit.reveal(first, 2, 2))
            check(page() == before && visit.reveal(host, 2, 1) && page().narration == listOf("Y"))
            check(!visit.replace(host, slot))
            val finished = slot.last
            check(finished.progressUnits == 37L && finished.activeMs == 10L && finished.question == null)
            check(finished.pendingCount == 2 && finished.events == listOf(
                Reveal(0, 1, false, false), Reveal(1, 2, false, false), Decision(7, 2, null),
                Decision(8, 2, 1), Reveal(2, 10, false, false), Decision(9, 10, choice)
            ))
            check(visit.takeDecision(host, 9) == null && visit.takeDecision(host, 8) == Decision(8, 2, 1))
            check(visit.takeDecision(host, 9) == Decision(9, 10, choice))
            check(!visit.replace(host, slot) && slot.last == finished.copy(pendingCount = 0))
            check(visit.reveal(host, 2, 2) && page().narration == listOf("Y", "Z"))
            return finished
        }
        val uninterrupted = checkNotNull(play())
        for (paused in listOf(false, true)) {
            check(play(Claim.Exact, paused) == uninterrupted)
            check(play(if (choice == null) Claim.Missing else Claim.LostEdit, paused) == null)
        }
    }
    println("P33.09 8 interrupted suffixes, 4 failed claims closed, 4 exact returns match 2 uninterrupted controls")
}

private fun pendingCaptionTimeout() {
    val definition = StreamDef("s", AppId("a"), listOf(
        StreamCue(0, Open), StreamCue(1, Caption), StreamCue(2, Caption)
    ))
    for (paused in listOf(false, true)) for (rewind in listOf(false, true)) {
        var lookup: (() -> Unit)? = null
        val selector = StreamSelector(definition) {
            when (it) {
                0 -> StreamSource(listOf("N"), "T", "A")
                1 -> StreamSource(listOf("X"))
                else -> {
                    lookup?.invoke()
                    StreamSource(listOf("Y", "Z"))
                }
            }
        }
        val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2), Cue(2, 4)))
        val visit = StreamVisit(selector, run)
        val old = checkNotNull(visit.attach(0))
        check(old.open(0, 7, 4, 2) && old.change(2, Rate.DoubleTime) && visit.reveal(old, 1, 1))
        val before = checkNotNull(visit.current())
        check(before.caption == listOf("X") && visit.pause(old, 3))
        val host = checkNotNull(visit.attach(600_003))
        check(host.change(600_003, Rate.Extended) && host.fuse(600_007, 7)?.remainingUnits == 1L)
        check(!visit.reveal(host, 2, 1) && visit.takeDecision(host, 7) == null)
        check(host.change(600_007, Rate.Untimed) && host.change(600_007, Rate.Extended))
        check(!host.choose(600_008, 7, 1))
        check(host.open(600_008, 8, 3, 2) && host.choose(600_008, 8, 1))
        val journal = listOf(Reveal(0, 1, false, false), Reveal(1, 2, false, false),
            Reveal(2, 8, false, false), Decision(7, 8, null), Decision(8, 8, 1))
        val history = mutableListOf(Edit(0, Rate.Standard), Edit(2, Rate.DoubleTime), Edit(3, Rate.Extended),
            Edit(7, Rate.Untimed), Edit(7, Rate.Extended))
        val originals = run.journal().filterIsInstance<Decision>()
        check(run.journal() == journal && !old.consume(originals.first()) && visit.current() == before)
        val copies = mutableListOf<List<Decision>>()
        fun transfer(owner: Host?, pending: Int, commit: Boolean, restoreCount: Int = pending): Boolean {
            var saved: Snapshot? = null
            val result = visit.replace(owner, object : Handoff {
                override fun publish(snapshot: Snapshot): Boolean {
                    check(saved == null && visit.current() == null && visit.attach(0) == null)
                    check(snapshot.events == journal && snapshot.history == history && snapshot.question == null)
                    check(snapshot.activeMs == 8L && snapshot.progressUnits == 25L && snapshot.pendingCount == pending)
                    val offered = snapshot.events.filterIsInstance<Decision>()
                    check(offered.indices.all { offered[it] !== originals[it] })
                    copies.add(offered)
                    saved = snapshot
                    return commit
                }
                override fun claim(): Snapshot {
                    check(commit && visit.current() == null && visit.attach(0) == null)
                    val value = checkNotNull(saved)
                    saved = null
                    val events = value.events.map { if (it is Decision) it.copy() else (it as Reveal).copy() }
                    copies.add(events.filterIsInstance<Decision>())
                    // Simulate a storage buffer reused after the pending option was compared.
                    val decoded = object : AbstractList<Event>() {
                        override val size = events.size
                        var read = false
                        override fun get(index: Int): Event {
                            if (pending == 1 && index == lastIndex) {
                                if (read) return Decision(8, 8, 0)
                                read = true
                            }
                            return events[index]
                        }
                    }
                    return value.copy(events = decoded, history = value.history.map { it.copy() },
                        cues = value.cues.map { it.copy() }, pendingCount = restoreCount)
                }
            })
            check((saved == null) == commit)
            return result
        }

        if (paused) check(visit.pause(host, 600_008))
        val selected = if (paused) null else host
        lookup = {
            lookup = null
            check(!transfer(selected, 2, false))
        }
        check(visit.current() == before && copies.size == 1 && !host.consume(copies.single().first()))
        lookup = {
            lookup = null
            check(transfer(selected, 2, true))
        }
        check(visit.current() == null && copies.size == 3)
        val current = checkNotNull(visit.attach(20))
        check(!host.consume(originals.first()) && visit.takeDecision(host, 7) == null)
        check(!current.consume(originals.first()) && copies.none { current.consume(it.first()) })
        check(visit.takeDecision(current, 8) == null)
        val timeout = checkNotNull(visit.takeDecision(current, 7))
        check(timeout == originals.first() && timeout !== originals.first() && copies.none { it.first() === timeout })
        check(!current.consume(timeout) && visit.takeDecision(current, 7) == null && visit.current() == before)
        check(!visit.reveal(host, 2, 2) && visit.reveal(current, 2, 1))
        val after = before.copy(caption = listOf("Y"))
        check(current.change(20, Rate.DoubleTime) && visit.pause(current, 20))
        val returned = checkNotNull(visit.attach(600_020))
        check(returned.change(600_020, Rate.Extended))
        history.addAll(listOf(Edit(8, Rate.DoubleTime), Edit(8, Rate.Extended)))
        if (paused) check(visit.pause(returned, 600_020))
        val middle = if (paused) null else returned
        check(!transfer(middle, 1, false) && visit.current() == after)
        check(copies.none { returned.consume(it.last()) })
        check(transfer(middle, 1, true, if (rewind) 2 else 1) == !rewind)
        check(visit.takeDecision(current, 8) == null && visit.takeDecision(returned, 8) == null)
        if (rewind) {
            check(visit.attach(0) == null && visit.current() == null)
            continue
        }
        val last = checkNotNull(visit.attach(0))
        check(!last.consume(timeout) && visit.takeDecision(last, 7) == null && !last.open(0, 7))
        check(!last.consume(originals.last()) && copies.none { last.consume(it.last()) })
        val choice = checkNotNull(visit.takeDecision(last, 8))
        check(choice == originals.last()) { "Resumed an unverified option from a reused storage buffer" }
        check(choice !== originals.last() && copies.none { it.last() === choice })
        check(visit.takeDecision(last, 8) == null && visit.current() == after && visit.reveal(last, 2, 2))
        check(transfer(last, 0, true))
        val empty = checkNotNull(visit.attach(0))
        check(visit.takeDecision(empty, 7) == null && visit.takeDecision(empty, 8) == null)
        check(visit.current() == after.copy(caption = listOf("Y", "Z")))
    }
    println("P33.09 four caption transfers with seven speed entries, two rewinds retired, two suffixes drained 2/1/0")
}

private fun captionTransfer() {
    val definition = StreamDef("s", AppId("a"), listOf(StreamCue(0, Open), StreamCue(1, Caption)))
    var onCaption: (() -> Unit)? = null
    val selector = StreamSelector(definition) {
        if (it == 0) StreamSource(listOf("N"), "T", "A") else {
            onCaption?.invoke()
            StreamSource(listOf("X", "Y"))
        }
    }
    val slot = object : Handoff {
        var last: Snapshot? = null
        private var saved: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            check(saved == null)
            saved = snapshot
            return true
        }
        override fun claim() = saved.also {
            last = it
            saved = null
        }
    }
    val stage = StreamDirector(RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1))))
    val first = checkNotNull(stage.attach(0))
    check(first.tick(1))
    val oldReveal = stage.reveals().single()
    check(stage.replace(first, slot))
    val offered = checkNotNull(slot.last).events.single()
    val fresh = stage.reveals().single()
    check(oldReveal == offered && offered == fresh)
    check(oldReveal !== offered && oldReveal !== fresh && offered !== fresh) { "Reused a stage reveal" }
    for (paused in listOf(true, false)) for (inverseBefore in listOf(true, false)) {
        val visit = StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2))))
        val old = checkNotNull(visit.attach(0))
        check(old.tick(2) && visit.reveal(old, 1, 1))
        val first = checkNotNull(visit.current())
        val delivered = mutableListOf<OnAir<AppId>>()
        lateinit var owner: Host
        onCaption = {
            onCaption = null
            check(old.change(2, Rate.DoubleTime))
            if (inverseBefore) check(old.change(2, Rate.Standard))
            if (paused) check(visit.pause(old, 2))
            check(visit.replace(if (paused) null else old, slot))
            owner = checkNotNull(visit.attach(600_002))
            if (!inverseBefore) check(owner.change(600_002, Rate.Standard))
            delivered.add(checkNotNull(visit.current()))
        }
        visit.current()?.let { delivered.add(it) }
        check(delivered == listOf(first)) { "Expected one current caption, got ${delivered.size}" }
        check(!old.tick(600_003) && !visit.reveal(old, 1, 2) && visit.current() == first)
        check(visit.reveal(owner, 1, 2) && visit.current() == first.copy(caption = listOf("X", "Y")))
        check(visit.replace(owner, slot))
        val state = checkNotNull(slot.last)
        check(state.activeMs == 2L && state.progressUnits == 12L)
        check(state.history == listOf(Edit(0, Rate.Standard), Edit(2, Rate.DoubleTime), Edit(2, Rate.Standard)))
    }
    println("P33.09 four inverse edit handoffs, one current caption each, unchanged instant and exact history")

    val history = listOf(Edit(0, Rate.Standard), Edit(2, Rate.DoubleTime), Edit(2, Rate.Standard))
    for (paused in listOf(false, true)) for (intact in listOf(false, true)) {
        val visit = StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2))))
        val old = checkNotNull(visit.attach(0))
        check(old.change(2, Rate.DoubleTime) && visit.reveal(old, 1, 1))
        val first = checkNotNull(visit.current())
        check(visit.pause(old, 2) && visit.replace(null, slot))
        val owner = checkNotNull(visit.attach(600_002))
        check(!old.tick(600_002) && owner.change(600_002, Rate.Standard))
        if (paused) check(visit.pause(owner, 600_002))
        val selected = if (paused) null else owner
        var attempts = 0
        var claims = 0
        val retry = object : Handoff {
            override fun publish(snapshot: Snapshot): Boolean {
                check(snapshot.history == history && snapshot.activeMs == 2L && snapshot.progressUnits == 12L)
                check(visit.attach(600_002) == null && !owner.tick(600_002))
                check(visit.current() == null) { "Caption escaped during publish, paused=$paused" }
                if (++attempts == 1) return false
                return slot.publish(snapshot)
            }
            override fun claim(): Snapshot {
                check(++claims == 1 && attempts == 2 && visit.current() == null)
                val saved = checkNotNull(slot.claim())
                // Keep both the final rate and the instant equal, losing only the intervening edit.
                return if (intact) saved else saved.copy(history = listOf(history.first(), history.last()))
            }
        }
        onCaption = {
            onCaption = null
            check(!visit.replace(selected, retry))
        }
        check(visit.current() == first && attempts == 1 && claims == 0)
        if (paused) check(!owner.tick(600_002))
        onCaption = {
            onCaption = null
            check(visit.replace(selected, retry) == intact)
        }
        check(visit.current() == null && attempts == 2 && claims == 1)
        check(!owner.tick(600_003) && !visit.reveal(owner, 1, 2))
        if (intact) {
            val returned = checkNotNull(visit.attach(20))
            check(visit.current() == first && visit.reveal(returned, 1, 2))
            check(visit.current() == first.copy(caption = listOf("X", "Y")))
        } else {
            check(visit.current() == null && visit.attach(20) == null && !visit.replace(null, retry))
            check(attempts == 2 && claims == 1)
        }
    }
    println("P33.09 four refused caption lookups, two exact returns, two lost edits retired, zero nested captions")
}

private fun handoffBoundaries() {
    val definition = StreamDef("s", AppId("a"), listOf(StreamCue(0, Open), StreamCue(1, Caption), StreamCue(2, End)))
    var onLookup: (() -> Unit)? = null
    val selector = StreamSelector(definition) {
        onLookup?.invoke()
        when (it) {
            0 -> StreamSource(listOf("N"), "T", "A")
            1 -> StreamSource(listOf("X", "Y"))
            else -> StreamSource(emptyList())
        }
    }
    fun director() = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2), Cue(2, 5)))
    val never = object : Handoff {
        override fun publish(snapshot: Snapshot): Boolean = error("Stale owner published")
        override fun claim(): Snapshot? = error("Unexpected claim")
    }
    val run = director()
    val visit = StreamVisit(selector, run)
    val first = checkNotNull(visit.attach(0))
    check(first.change(2, Rate.DoubleTime) && first.tick(3) && visit.reveal(first, 1, 1))
    val page = checkNotNull(visit.current())
    check(page.caption == listOf("X") && visit.attach(3) == null)
    fun blocked(host: Host) {
        check(!host.tick(700_000) && !visit.reveal(host, 1, 2))
        check(!visit.pause(host, 700_000) && !visit.finishEpisode(host, 700_000))
        check(!visit.replace(host, never) && !visit.replace(null, never) && visit.attach(10) == null)
    }
    val refusal = object : Handoff by never {
        override fun publish(snapshot: Snapshot): Boolean {
            check(snapshot.progressUnits == 15L && snapshot.activeMs == 3L)
            blocked(first)
            return false
        }
    }
    check(!visit.replace(first, refusal) && run.current(first) && visit.current() == page)
    check(visit.pause(first, 3) && !visit.replace(null, refusal) && visit.current() == page)
    check(visit.attach(-1) == null)
    val second = checkNotNull(visit.attach(600_003))
    check(!visit.replace(first, never) && second.change(600_003, Rate.Extended) && second.tick(600_004))
    val accepted = object : Handoff {
        private var saved: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            blocked(second)
            check(snapshot.history == listOf(Edit(0, Rate.Standard), Edit(2, Rate.DoubleTime), Edit(3, Rate.Extended)))
            check(snapshot.progressUnits == 17L && snapshot.activeMs == 4L)
            saved = snapshot.copy()
            return true
        }
        override fun claim(): Snapshot? {
            blocked(second)
            return saved.also { saved = null }
        }
    }
    check(visit.replace(second, accepted) && visit.current() == page)
    val next = checkNotNull(visit.attach(0))
    blocked(second)
    check(visit.reveal(next, 1, 2) && next.tick(6) && visit.current()?.caption == listOf("X", "Y"))
    check(next.tick(7) && visit.state() == StreamProjection.Ended("s", 11L))

    val nested = StreamVisit(selector, director())
    val original = checkNotNull(nested.attach(0))
    check(original.tick(2))
    val pausedSlot = object : Handoff {
        private var saved: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            saved = snapshot
            return true
        }
        override fun claim() = saved.also { saved = null }
    }
    onLookup = {
        onLookup = null
        check(nested.pause(original, 2) && nested.replace(null, pausedSlot))
    }
    check(!nested.reveal(original, 1, 2) && nested.current()?.caption == emptyList<String>())
    val returned = checkNotNull(nested.attach(0))
    onLookup = {
        onLookup = null
        check(returned.tick(0))
    }
    check(!nested.reveal(returned, 1, 2) && nested.reveal(returned, 1, 1))

    val final = StreamVisit(StreamSelector(definition) {
        onLookup?.invoke()
        StreamSource(listOf("X"), "T", "A")
    }, director())
    val last = checkNotNull(final.attach(0))
    check(last.tick(5))
    onLookup = {
        onLookup = null
        check(final.reveal(last, 2, 1))
    }
    check(!final.reveal(last, 1, 1) && final.state() == StreamProjection.Ended("s", 5L))
    onLookup = {
        onLookup = null
        check(nested.close(returned, 0))
    }
    check(nested.current() == null)

    for (paused in listOf(false, true)) {
        val source = director()
        val prior = StreamVisit(selector, source)
        val old = checkNotNull(prior.attach(0))
        check(old.tick(2) && (!paused || prior.pause(old, 2)))
        val external = checkNotNull(source.restore(source.checkpoint(), 20))
        check(!prior.reveal(old, 1, 1) && !prior.replace(if (paused) null else old, never))
        check(prior.attach(20) == null && source.current(external))
    }
    for (missing in listOf(false, true)) {
        val prior = StreamVisit(selector, director())
        val old = checkNotNull(prior.attach(0))
        check(old.change(2, Rate.Extended) && prior.pause(old, 2))
        val stale = object : Handoff {
            private var saved: Snapshot? = null
            override fun publish(snapshot: Snapshot): Boolean {
                if (!missing) saved = snapshot.copy(history = snapshot.history.dropLast(1))
                return true
            }
            override fun claim() = saved.also { saved = null }
        }
        check(!prior.replace(null, stale) && prior.current() == null)
        check(prior.attach(0) == null && !prior.replace(null, never) && !old.tick(3))
    }
    println("P33.09 active and paused refusals, 17 sixths, four nested lookups, two late owners, two failed claims")
}

private enum class Interrupt { End, PublishLost, ClaimLost }

private fun lateNotice() {
    val app = AppId("a")
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    val idle = Idle("A", "-")
    val definition = StreamDef("s", app, listOf(
        StreamCue(0, Open), StreamCue(1, Caption), StreamCue(1, Reaction),
        StreamCue(1, Effect, LightsDown), StreamCue(2, Effect, WhiteOut)
    ))
    val schedule = listOf(Cue(0, 1), Cue(1, 2), Cue(2, 4))
    val history = listOf(Edit(0, Rate.Standard), Edit(2, Rate.DoubleTime), Edit(3, Rate.Extended),
        Edit(3, Rate.DoubleTime))
    val journal = listOf(Reveal(0, 1, false, false), Reveal(1, 2, false, false))
    val leaks = mutableListOf<String>()
    for (paused in listOf(false, true)) for (stop in Interrupt.entries) {
        var onCaption: (() -> Unit)? = null
        val selector = StreamSelector(definition) {
            when (it) {
                0 -> StreamSource(listOf("N"), "T", "A")
                1 -> {
                    onCaption?.invoke()
                    StreamSource(listOf("X", "Y"), reaction = IndexedValue(1, "+"))
                }
                else -> error("Extra stage cue")
            }
        }
        val run = RealtimeRun(60_000, StoryInstant(1), schedule)
        val visit = StreamVisit(selector, run)
        val notice = visit.opening
        val first = checkNotNull(visit.attach(0))
        check(first.change(2, Rate.DoubleTime) && first.open(2, 7, 20) && visit.reveal(first, 1, 1))
        val now = if (paused) 600_003L else 3L
        val owner = if (paused) {
            check(visit.pause(first, 3) && !visit.finishEpisode(first, now))
            checkNotNull(visit.attach(now))
        } else first
        check(owner.change(now, Rate.Extended) && owner.change(now, Rate.DoubleTime))
        val cached = checkNotNull(visit.current())
        val prefix = plugin.page(app, cached, notice) as Live
        check(prefix.narration == listOf("X") && prefix.edgeReaction == null && prefix.effect == LightsDown)
        val lost = IllegalStateException("No acknowledgement")
        var claims = 0
        val slot = object : Handoff {
            override fun publish(snapshot: Snapshot): Boolean {
                check(snapshot.question?.item == 7 && snapshot.history == history && snapshot.events == journal)
                check(snapshot.activeMs == 3L && snapshot.progressUnits == 15L)
                if (stop == Interrupt.PublishLost) throw lost
                return true
            }
            override fun claim(): Snapshot? {
                claims++
                throw lost
            }
        }
        var reads = 0
        onCaption = {
            if (++reads == 2) {
                onCaption = null
                // The page copy can outlive both the notice and the in-flight caption validation.
                val delayed = object : AbstractList<String>() {
                    override val size = 1
                    override fun get(index: Int): String {
                        if (stop == Interrupt.End) check(visit.finishEpisode(owner, now + 2))
                        else check(runCatching { visit.replace(owner, slot) }.exceptionOrNull() === lost)
                        return cached.caption[index]
                    }
                }
                if (plugin.page(app, cached.copy(caption = delayed), notice) != idle) leaks.add("$stop copying")
            }
        }
        check(!visit.reveal(owner, 1, 2) && reads == 2 && visit.current() == null)
        check(run.history() == history && run.journal() == journal)
        check(claims == if (stop == Interrupt.ClaimLost) 1 else 0)
        val sealed = run.checkpoint()
        if (stop == Interrupt.End) {
            check(sealed.activeMs == 5L && visit.state() == StreamProjection.Ended("s", 5L))
        } else {
            check(sealed.activeMs == 3L && visit.state() == StreamProjection.None)
        }
        check(!visit.replace(null, slot) && visit.attach(0) == null && !visit.finishEpisode(owner, now + 3))

        val next = StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1), schedule))
        val fresh = checkNotNull(next.attach(0))
        check(fresh.tick(2) && fresh.open(2, 7, 20) && next.reveal(fresh, 1, 1))
        check(!owner.choose(now + 3, 7, null) && visit.takeDecision(owner, 7) == null)
        check(!visit.reveal(owner, 1, 2) && next.takeDecision(fresh, 7) == null)
        check(run.checkpoint() === sealed && run.history() == history && run.journal() == journal)
        if (plugin.page(app, cached, notice) != idle) leaks.add("$stop cached")
        check(plugin.page(app, next.current(), notice) == idle)
        check(plugin.page(app, next.current(), next.opening) == prefix)
        check(fresh.choose(2, 7, 0) && next.takeDecision(fresh, 7) == Decision(7, 2, 0))
        check(next.reveal(fresh, 1, 2) && plugin.page(app, next.current(), notice) == idle)
        check(next.current()?.caption == listOf("X", "Y"))
    }
    check(leaks.isEmpty()) { "Retired notice delivered " + leaks.joinToString() }
    println("P33.09 2 ends at 5 active ms, 4 lost replies, 6 stale dismissals, 0 extra cues or late pages")
}

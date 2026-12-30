package studio.surfaces

import java.nio.file.Files
import studio.engine.query.GuidanceTable
import studio.engine.query.StuckFacts
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord
import studio.script.model.of
import studio.surfaces.guide.*
import studio.surfaces.tool.ToolFallback
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.TipsPage

private fun changedReader(book: SkillBook, mark: CoachMark) {
    val player = ReturningPlayer(true, emptySet()) { error("No import") }
    val prompt = player.open(book, Skill.Compare)
    val heard = mutableListOf<String>()
    var starts = 0
    var guide = GuidanceA11y(true, CoachPolicy { starts++ }, prompt, heard::add)
    fun visit(reader: Boolean) {
        val old = guide
        check(prompt.returnFromSettings(checkNotNull(prompt.openSettings()), replay = false))
        guide = checkNotNull(old.restore(reader, heard::add))
        old.promptSpoken(0)
        check(!old.visible(20_000, CoachContext(20_000), mark, "G"))
    }
    fun frame(now: Long, mode: Guidance, stuck: Int = 2, idle: Long = now) =
        guide.visible(now, CoachContext(idle, mode, stuck), mark, "G")
    check(prompt.firstUse)
    guide.promptSpoken(0)
    visit(false)
    check(!frame(10_000, Guidance.Off))
    guide.promptSpoken(1)
    visit(true)
    check(!frame(11_000, Guidance.Full))
    guide.promptSpoken(11_000)
    check(!frame(16_999, Guidance.Full))
    visit(true)
    check(!frame(17_000, Guidance.Full, idle = 5_999))
    check(!frame(17_000, Guidance.Light, stuck = 1))
    check(frame(17_000, Guidance.Light) && frame(17_001, Guidance.Light))
    visit(false)
    check(frame(17_002, Guidance.Full) && !frame(17_003, Guidance.Off))
    check(starts == 1 && heard == listOf("M\nG") && book.known() == setOf(Skill.Compare))
    check(!player.open(book, Skill.Compare).firstUse)
    player.forget(book)
}

private fun dismissalAndReplay(book: SkillBook, mark: CoachMark) {
    val owner = ReturningPlayer(true, emptySet()) { error("No import") }
    val heard = mutableListOf<String>()
    var starts = 0
    fun occurrence(replay: Boolean, dismiss: Boolean) {
        val prompt = owner.open(book, Skill.Compare)
        check(prompt.returning == !prompt.firstUse)
        if (replay) check(prompt.showAgain())
        val policy = CoachPolicy { starts++ }
        lateinit var reader: GuidanceA11y
        fun frame(now: Long, stuck: Int) = reader.visible(now, CoachContext(8_000, stuck = stuck), mark, "G")
        reader = GuidanceA11y(true, policy, prompt) {
            heard.add(it)
            check(frame(6_001, 2))
            if (dismiss) policy.close()
        }
        reader.promptSpoken(1)
        check(!frame(6_000, 2))
        if (prompt.returning) check(!frame(6_001, 1))
        val eligible = prompt.available
        check(frame(6_001, 2) == (eligible && !dismiss))
        check(frame(6_002, 2) == (eligible && !dismiss))
        policy.close()
        prompt.close()
        check(!frame(6_003, 2))
    }
    occurrence(replay = false, dismiss = true)
    check(starts == 1 && heard == listOf("M\nG"))
    occurrence(replay = false, dismiss = false)
    check(starts == 1 && heard.size == 1)
    occurrence(replay = true, dismiss = false)
    check(starts == 2 && heard == List(2) { "M\nG" })
}

private fun exercise(book: SkillBook, mark: CoachMark) {
    val owner = ReturningPlayer(true, emptySet()) { error("No import") }
    val heard = mutableListOf<String>()
    val idle = CoachContext(50_000)
    var frames = 0
    val prompt = owner.open(book, Skill.Clock)
    val reader = GuidanceA11y(true, CoachPolicy { frames++ }, prompt, heard::add)
    fun visible(at: Long) = reader.visible(at, idle, mark, "G")
    check(!visible(20_000))
    reader.promptSpoken(20_000)
    reader.promptSpoken(24_000)
    check(!visible(25_999) && heard.isEmpty())
    check(visible(26_000) && visible(26_010) && frames == 1 && heard == listOf("M\nG"))
    val next = owner.open(book, Skill.Proof)
    val touched = GuidanceA11y(true, CoachPolicy { error("Interrupted") }, next, heard::add)
    check(!touched.visible(0, idle.copy(touched = true), mark, "G"))
    touched.promptSpoken(5)
    check(!touched.visible(6_005, idle, mark, "G"))
    val plain = owner.open(book, Skill.Proof)
    check(GuidanceA11y(false, CoachPolicy {}, plain, heard::add).visible(0, idle, mark, "G"))
    check(heard.size == 1)

    val shape = ShapeHint(KindWord.WrittenLine, place = HintPlace(7, "A7", PlaceWord.Paper, "P9"))
    val ladder = HintLadder(2, 1, listOf("W0"), shape, true, ToolFallback.Always)
    val accepted = mutableListOf<HintTaken>()
    val apps = mutableListOf<Int>()
    val opened = mutableListOf<Int>()
    fun facts() = StuckFacts(0, 0, 0, 0, accepted.size)
    fun buttons() = ladder.buttons(prompt, ::facts, { d, n -> "L$d/$n" }, { "Open $it" },
        apps::add, "O", opened::add, accepted::add)
    val initial = buttons()
    check(initial.map { it.label } == listOf("L1/4", "L2/4", "L3/4", "L4/4"))
    check(initial.drop(1).all { it.activate == null })
    val lines = listOf("W0", HintWords().kind(KindWord.WrittenLine), HintWords().place(PlaceWord.Paper, "P9"))
    repeat(3) {
        check(buttons().first().label == "L${it + 1}/4")
        val press = checkNotNull(buttons().first().activate)
        press()
        press()
        check(accepted.size == it + 1 && ladder.view(facts())?.line == lines[it])
    }
    val place = buttons()
    check(place.map { it.label } == listOf("Open A7", "L4/4"))
    val jump = checkNotNull(place.first().activate)
    jump()
    checkNotNull(place.last().activate)()
    jump()
    val choose = checkNotNull(buttons().single().activate)
    choose()
    ladder.close()
    choose()
    check(buttons().isEmpty() && apps == listOf(7) && opened == listOf(2))
    check(accepted.map { it.kind } == listOf(HintType.Written, HintType.Kind, HintType.Place, HintType.Options))

    val cancelled = HintLadder(3, 1, emptyList(), null, false, ToolFallback.Always)
    val stale = cancelled.buttons(prompt, ::facts, { _, _ -> "D" }, { it }, {}, "O", {}) { error("Stale") }
    cancelled.close()
    checkNotNull(stale.single().activate)()

    val waiting = HintLadder(4, 2, emptyList(), shape, true, ToolFallback.Always)
    val late = waiting.buttons(prompt, ::facts, { _, _ -> "D" }, { it }, {}, "O", {}) { error("Reset") }
    owner.storyReset()
    checkNotNull(late.first().activate)()
    check(!visible(30_000) && heard.size == 1)
    owner.forget(book)
}

private fun resetDuringCallback(book: SkillBook, mark: CoachMark) {
    val owner = ReturningPlayer(true, emptySet()) { error("No import") }
    for (forget in listOf(false, true)) for (duringSpeech in listOf(false, true)) {
        val prompt = owner.open(book, Skill.Compare)
        var starts = 0
        var announcements = 0
        lateinit var reader: GuidanceA11y
        fun frame() = reader.visible(6_000, CoachContext(6_000), mark, "G")
        fun reset() {
            if (forget) owner.forget(book) else owner.storyReset()
            check(!frame())
        }
        val policy = CoachPolicy {
            starts++
            if (!duringSpeech) reset()
        }
        reader = GuidanceA11y(true, policy, prompt) {
            announcements++
            reset()
        }
        reader.promptSpoken(0)
        check(!frame() && !frame() && !prompt.showAgain())
        check(starts == 1 && announcements == (if (duringSpeech) 1 else 0))
        val fresh = owner.open(book, Skill.Compare)
        check(fresh.firstUse == forget && fresh.claim(1) == forget)
        owner.forget(book)
    }
}

private fun foreignPlayer(book: SkillBook, other: SkillBook) {
    fun open(target: SkillBook) = ReturningPlayer(true, emptySet()) { error("No import") }.open(target, Skill.Search)
    val first = open(book)
    val second = open(other)
    val ladder = HintLadder(1, 2, emptyList(), group, true, ToolFallback.Never, prompt = first)
    fun refuse(live: HintLadder) {
        check(live.restore(second, 1, 2) == null)
        check(live.buttons(second, { error("Foreign facts") }, { _, _ -> error("Foreign label") },
            { it }, {}, "O", {}) { error("Foreign receipt") }.isEmpty())
    }
    refuse(ladder)
    val restored = checkNotNull(ladder.restore(first, 1, 2))
    refuse(restored)
    val buttons = restored.buttons(first, { baseFacts }, { d, n -> "$d/$n" },
        { it }, {}, "O", {}) { error("Retired") }
    check(buttons.first().label == "1/2")
    first.close()
    checkNotNull(buttons.first().activate)()
    check(second.active && other.known().isEmpty())
}

private fun profileReplacement(book: SkillBook, other: SkillBook, mark: CoachMark, readerFirst: Boolean) {
    val host = GuidanceProfiles()
    val a = ReturningPlayer(true, emptySet()) { error("Import") }
    val b = ReturningPlayer(true, emptySet()) { error("Import") }
    val question = Interaction(Interaction.Kind.Proof, setOf(Interaction.Form.Pin, Interaction.Form.LogRow))
    val primary = Skill.of(question).first()
    check(primary == Skill.Search)
    val first = host.select(a, book)
    val old = checkNotNull(first.open(primary))
    val covered = checkNotNull(first.open(Skill.Compare))
    val settings = checkNotNull(covered.openSettings())
    val reader = GuidanceA11y(true, CoachPolicy { error("Stale start") }, old) { error("Stale speech") }
    val accepted = mutableListOf<HintTaken>()
    var reads = 0
    fun taps(prompt: ReturningPlayer.Prompt): List<() -> Unit> {
        val ladder = HintLadder(1, 0, emptyList(), ShapeHint(KindWord.WrittenLine),
            true, ToolFallback.Never, prompt = prompt)
        fun facts(): StuckFacts {
            reads++
            return baseFacts.copy(hintSteps = accepted.size)
        }
        val sheet = ladder.sheetFor(prompt, { prompt.presentation }, ::facts, GuidanceTable(3),
            HintWords(), labels, accepted::add)
        val buttons = ladder.buttons(prompt, ::facts, { d, n -> "$d/$n" }, { it }, {}, "O", {}, accepted::add)
        val both = listOf(checkNotNull(sheet?.request), checkNotNull(buttons.single().activate))
        return if (readerFirst) both.reversed() else both
    }
    check(old.firstUse)
    val stale = taps(old)
    val away = host.select(b, other)
    val middle = checkNotNull(away.open(primary))
    val current = host.select(a, book)
    check(!middle.active && away.open(primary) == null && first.open(primary) == null)
    check(!covered.returnFromSettings(settings, replay = true))
    val fresh = checkNotNull(current.open(primary))
    check(!fresh.firstUse && fresh.available && !old.active)
    val live = taps(fresh)
    val before = reads
    reader.promptSpoken(0)
    check(!reader.visible(6_000, CoachContext(6_000), mark, "G") && !old.showAgain())
    stale.forEach { it() }
    check(reads == before && accepted.isEmpty())
    live.forEach { it() }
    stale.forEach { it() }
    check(accepted.single() == HintTaken(1, 0, 0, HintType.Kind))
    book.record(fresh.primary, SkillEvent.DoneAssisted)
    val same = host.select(a, book)
    check(!fresh.active && current.open(primary) == null)
    val returning = checkNotNull(same.open(primary))
    check(returning.returning && !returning.claim(1))
    host.clear()
    check(!returning.active && same.open(primary) == null)
    check(book.known() == setOf(primary) && book.firstTime(primary) && other.known().isEmpty())
}

private fun interruptedHint(book: SkillBook, other: SkillBook, readerFirst: Boolean, committed: Boolean) {
    val host = GuidanceProfiles()
    val a = ReturningPlayer(true, emptySet()) { error("Import") }
    val b = ReturningPlayer(true, emptySet()) { error("Import") }
    val first = host.select(a, book)
    val old = checkNotNull(first.open(Skill.Search))
    lateinit var returned: GuidanceProfiles.Selection
    val accepted = mutableListOf<HintTaken>()
    fun switch() {
        val away = host.select(b, other)
        checkNotNull(away.open(Skill.Search))
        returned = host.select(a, book)
        check(!old.active && first.open(Skill.Search) == null && away.open(Skill.Search) == null)
    }
    fun ladder(prompt: ReturningPlayer.Prompt) =
        HintLadder(1, 0, emptyList(), ShapeHint(KindWord.WrittenLine), true, ToolFallback.Never, prompt = prompt)
    fun taps(selection: GuidanceProfiles.Selection, prompt: ReturningPlayer.Prompt, ladder: HintLadder): List<() -> Unit> {
        val send = selection.hints(prompt, ladder, ready = {
            if (selection === first && !committed) switch()
            true
        }) {
            accepted.add(it)
            if (selection === first) switch()
            true
        }
        fun facts() = baseFacts.copy(hintSteps = accepted.size)
        val sheet = ladder.sheetFor(prompt, { prompt.presentation }, ::facts, GuidanceTable(3), HintWords(), labels, send)
        val buttons = ladder.buttons(prompt, ::facts, { d, n -> "$d/$n" }, { it }, {}, "O", {}, send)
        val pair = listOfNotNull(sheet?.request, buttons.singleOrNull()?.activate)
        return if (readerFirst) pair.reversed() else pair
    }
    val original = ladder(old)
    val stale = taps(first, old, original)
    check(stale.size == 2)
    stale.forEach { it() }
    check(accepted.size == (if (committed) 1 else 0))
    check(original.restore(old, 1, 0) == null && book.known().isEmpty())
    val fresh = checkNotNull(returned.open(Skill.Search))
    val live = taps(returned, fresh, ladder(fresh))
    check(live.size == (if (committed) 0 else 2))
    live.forEach { it() }
    stale.forEach { it() }
    check(accepted.single() == HintTaken(1, 0, 0, HintType.Kind))
    book.record(fresh.primary, SkillEvent.DoneAssisted)
    check(book.known() == setOf(Skill.Search) && book.firstTime(Skill.Search) && other.known().isEmpty())
}

private fun acceptedDuringLabel(book: SkillBook, interruptAt: Int) {
    val player = ReturningPlayer(true, emptySet()) { error("Import") }
    val selected = GuidanceProfiles().select(player, book)
    val prompt = checkNotNull(selected.open(Skill.Search))
    val ladder = HintLadder(8, 7, emptyList(), group, true, ToolFallback.Never, prompt = prompt)
    val receipts = mutableListOf<HintTaken>()
    val send = selected.hints(prompt, ladder, { true }, receipts::add)
    fun facts() = baseFacts.copy(hintSteps = receipts.size)
    val sheet = ladder.sheetFor(prompt, { prompt.presentation }, ::facts, GuidanceTable(3), HintWords(), labels, send)
    val take = checkNotNull(sheet?.request)
    var reads = 0
    var calls = 0
    fun controls() = ladder.buttons(prompt, { facts().also { reads++ } }, { depth, total ->
        calls++
        if (calls == interruptAt) take()
        "$depth/$total"
    }, { it }, {}, "O", {}, send)
    check(controls().isEmpty() && calls == interruptAt && reads == 1)
    val current = controls().single()
    check(current.label == "2/2" && current.activate != null && reads == 2)
    take()
    check(receipts.single() == HintTaken(8, 7, 0, HintType.Kind) && book.known().isEmpty())
    book.record(prompt.primary, SkillEvent.DoneAssisted)
    check(book.known() == setOf(Skill.Search) && book.firstTime(Skill.Search))
}

private fun settingsDuringPlace(book: SkillBook, readerFirst: Boolean) {
    val player = ReturningPlayer(true, emptySet()) { error("Import") }
    val selected = GuidanceProfiles().select(player, book)
    val prompt = checkNotNull(selected.open(Skill.Search))
    val prefix = listOf(HintTaken(8, 7, 0, HintType.Kind), HintTaken(8, 7, 1, HintType.Place))
    val accepted = mutableListOf<HintTaken>()
    val apps = mutableListOf<Int>()
    val options = mutableListOf<Int>()
    var delayed: (() -> Unit)? = null
    fun facts(): StuckFacts {
        val tap = delayed
        delayed = null
        tap?.invoke()
        return baseFacts.copy(hintSteps = prefix.size + accepted.size)
    }
    val blank = HintLadder(8, 7, emptyList(), group, true, ToolFallback.Always, prompt = prompt)
    var ladder = checkNotNull(blank.resume(prompt, facts(), prefix))
    fun send() = selected.hints(prompt, ladder, { true }, accepted::add)
    fun sheet() = checkNotNull(ladder.sheetFor(prompt, { prompt.presentation }, ::facts,
        GuidanceTable(3), HintWords(), labels, send()))
    var disclosures = 0
    fun controls(label: (String) -> String = { it }) = ladder.buttons(prompt, ::facts, { d, n ->
        disclosures++
        "$d/$n"
    }, label, apps::add, "O", options::add, send())
    val old = controls()
    val stale = sheet()
    lateinit var fresh: List<HintButton>
    val interrupted = controls {
        check(prompt.returnFromSettings(checkNotNull(prompt.openSettings()), replay = readerFirst))
        ladder = checkNotNull(ladder.restore(prompt, 8, 7))
        fresh = controls()
        it
    }
    check(interrupted.isEmpty() && disclosures == 2 && stale.action == null)
    check(old.map { it.label } == listOf("A7", "3/3") && fresh.map { it.label } == old.map { it.label })
    old.forEach { checkNotNull(it.activate)() }
    checkNotNull(stale.request)()
    check(apps.isEmpty() && accepted.isEmpty() && book.known().isEmpty())
    val jump = checkNotNull(fresh.first().activate)
    delayed = if (readerFirst) jump else checkNotNull(controls().first().activate)
    jump()
    check(apps == listOf(7)) { "Place dispatched $apps during one tap" }
    val taps = listOf(checkNotNull(fresh.last().activate), checkNotNull(sheet().request))
    (if (readerFirst) taps else taps.reversed()).forEach { it() }
    jump()
    val choose = checkNotNull(controls().single().activate)
    delayed = if (readerFirst) choose else checkNotNull(controls().single().activate)
    choose()
    check(options == listOf(8) && apps == listOf(7))
    check(accepted.single() == HintTaken(8, 7, 2, HintType.Options) && book.known().isEmpty())
    book.record(prompt.primary, SkillEvent.DoneAssisted)
    check(book.known() == setOf(Skill.Search) && book.firstTime(Skill.Search))
}

private fun transferDuringLaunch(book: SkillBook, readerFirst: Boolean) {
    val selected = GuidanceProfiles().select(ReturningPlayer(true, emptySet()) { error("Import") }, book)
    val prompt = checkNotNull(selected.open(Skill.Search))
    val view = checkNotNull(prompt.presentation)
    val prefix = listOf(HintTaken(8, 7, 0, HintType.Kind), HintTaken(8, 7, 1, HintType.Place))
    val accepted = mutableListOf<HintTaken>()
    val apps = mutableListOf<Int>()
    var reads = 0
    fun facts() = baseFacts.copy(hintSteps = prefix.size + accepted.size).also { reads++ }
    val blank = HintLadder(8, 7, emptyList(), group, true, ToolFallback.Always, prompt = prompt)
    val original = checkNotNull(blank.resume(prompt, facts(), prefix))
    val failure = IllegalStateException("Retired destination")
    lateinit var old: List<HintButton>
    var attempts = 0
    var prepared = 0
    fun replace(app: Int) {
        attempts++
        check(app == 7 && attempts == 1)
        val ladder = checkNotNull(original.restore(prompt, 8, 7))
        check(prompt.presentation === view)
        lateinit var jump: () -> Unit
        lateinit var sibling: () -> Unit
        val send = selected.hints(prompt, ladder, {
            prepared++
            jump()
            true
        }, accepted::add)
        fun controls() = ladder.buttons(prompt, ::facts, { d, n -> "$d/$n" }, { it }, {
            apps.add(it)
            if (apps.size == 1) sibling()
        }, "O", { error("Options not requested") }, send)
        val fresh = controls()
        check(fresh.map { it.label } == old.map { it.label } && fresh.map { it.label } == listOf("A7", "3/3"))
        jump = checkNotNull(fresh.first().activate)
        sibling = checkNotNull(controls().first().activate)
        val sheet = ladder.sheetFor(prompt, { prompt.presentation }, ::facts, GuidanceTable(3), HintWords(), labels, send)
        val requests = listOf(checkNotNull(fresh.last().activate), checkNotNull(sheet?.request))
        (if (readerFirst) requests else requests.reversed()).forEach { it() }
        throw failure
    }
    old = original.buttons(prompt, ::facts, { d, n -> "$d/$n" }, { it }, ::replace,
        "O", { error("Old options") }) { error("Old receipt") }
    check(runCatching(checkNotNull(old.first().activate)).exceptionOrNull() === failure)
    val before = reads
    old.forEach { checkNotNull(it.activate)() }
    check(reads == before && attempts == 1)
    check(apps == listOf(7)) { "Replacement Place dispatched $apps during Options readiness" }
    check(prepared == 1 && accepted.single() == HintTaken(8, 7, 2, HintType.Options))
    check(book.known().isEmpty())
    book.record(prompt.primary, SkillEvent.DoneAssisted)
    check(book.known() == setOf(Skill.Search) && book.firstTime(Skill.Search))
}

private fun failedHint(book: SkillBook, readerFirst: Boolean, duringCommit: Boolean) {
    val selected = GuidanceProfiles().select(ReturningPlayer(true, emptySet()) { error("Import") }, book)
    val prompt = checkNotNull(selected.open(Skill.Search))
    val prefix = listOf(HintTaken(8, 7, 0, HintType.Kind), HintTaken(8, 7, 1, HintType.Place))
    val writer = prefix.toMutableList()
    // The host still sees the old count until it reconciles a lost acknowledgement.
    val facts = baseFacts.copy(hintSteps = prefix.size)
    fun blank() = HintLadder(8, 7, emptyList(), group, true, ToolFallback.Always, prompt = prompt)
    val original = checkNotNull(blank().resume(prompt, facts, prefix))
    val ladder = checkNotNull(original.restore(prompt, 8, 7))
    val failure = IllegalStateException("Interrupted hint")
    val apps = mutableListOf<Int>()
    var preparations = 0
    lateinit var place: () -> Unit
    val send = selected.hints(prompt, ladder, ready = {
        preparations++
        place()
        true
    }) {
        writer.add(it)
        if (duringCommit) throw failure
        true
    }
    val buttons = ladder.buttons(prompt, { facts }, { d, n -> "$d/$n" }, { it }, {
        if (!duringCommit && preparations == 1) throw failure
        apps.add(it)
    }, "O", { error("Unexpected choice") }, send)
    place = checkNotNull(buttons.first().activate)
    val sheet = ladder.sheetFor(prompt, { prompt.presentation }, { facts }, GuidanceTable(3), HintWords(), labels, send)
    val readerTap = checkNotNull(buttons.last().activate)
    val sheetTap = checkNotNull(sheet?.request)
    val thrown = runCatching(if (readerFirst) readerTap else sheetTap).exceptionOrNull()
    check(preparations == 1 && book.known().isEmpty())
    if (!duringCommit) check(writer == prefix && apps.isEmpty())
    (if (readerFirst) sheetTap else readerTap)()
    val expected = prefix + HintTaken(8, 7, 2, HintType.Options)
    check(writer == expected && apps == listOf(7)) { "Options retry failed: $writer, apps=$apps" }
    val updated = facts.copy(hintSteps = writer.size)
    val restored = if (duringCommit) {
        check(thrown === failure && preparations == 1 && ladder.restore(prompt, 8, 7) == null)
        ladder.close()
        checkNotNull(blank().resume(prompt, updated, writer))
    } else {
        check(thrown == null && preparations == 2)
        checkNotNull(ladder.restore(prompt, 8, 7))
    }
    readerTap()
    sheetTap()
    check(restored.view(updated)?.action is HintAction.Options && writer == expected && book.known().isEmpty())
    book.record(prompt.primary, SkillEvent.DoneAssisted)
    check(book.known() == setOf(Skill.Search) && book.firstTime(Skill.Search))
}

private fun settingsReader(book: SkillBook, mark: CoachMark) {
    val player = ReturningPlayer(true, emptySet()) { error("No import") }
    book.record(Skill.Search, SkillEvent.Demonstrated)
    val prompt = player.open(book, Skill.Search)
    val heard = mutableListOf<String>()
    var starts = 0
    val before = GuidanceA11y(true, CoachPolicy { starts++ }, prompt) { error("Retired") }
    fun GuidanceA11y.frame(at: Long, level: Int = 2, help: Guidance = Guidance.Full) =
        visible(at, CoachContext(at, guidance = help, stuck = level), mark, "G")
    check(before.restore(heard::add) == null)
    val first = checkNotNull(prompt.openSettings())
    before.promptSpoken(0)
    check(before.restore(heard::add) == null && prompt.returnFromSettings(first, replay = true))
    val current = checkNotNull(before.restore {
        heard += it
        check(prompt.returnFromSettings(checkNotNull(prompt.openSettings()), replay = false))
    })
    before.promptSpoken(1)
    check(before.restore(heard::add) == null && !before.frame(7_000) && !current.frame(7_000))
    current.promptSpoken(7_000)
    check(!current.frame(12_999) && !current.frame(13_000, 1))
    check(!current.frame(13_000, help = Guidance.Off) && heard.isEmpty())
    check(!current.frame(13_000, help = Guidance.Light) && !current.frame(13_001))
    val last = checkNotNull(current.restore(heard::add))
    check(last.frame(13_001) && !last.frame(13_002, help = Guidance.Off) && !last.frame(13_003))
    check(heard == listOf("M\nG") && starts == 1)
    player.forget(book)
}

private fun settingsHint(book: SkillBook, mark: CoachMark) {
    val player = ReturningPlayer(true, emptySet()) { error("No import") }
    val question = Interaction(Interaction.Kind.Search, setOf(Interaction.Form.LogRow, Interaction.Form.Message))
    val prompt = player.open(book, question)
    val allowance = FirstUsePolicy(3, 5_000, true, null).forQuestion(prompt.firstUse)
    var ladder = HintLadder(8, 3, emptyList(), ShapeHint(KindWord.WrittenLine), true, ToolFallback.Never,
        prompt = prompt)
    val accepted = mutableListOf<HintTaken>()
    val heard = mutableListOf<String>()
    var starts = 0
    var guide = GuidanceA11y(true, CoachPolicy { starts++ }, prompt, heard::add)
    guide.promptSpoken(0)
    fun visit() {
        check(prompt.returnFromSettings(checkNotNull(prompt.openSettings()), replay = false))
        guide = checkNotNull(guide.restore(heard::add))
    }
    fun frame(mode: Guidance, stuck: Int) = guide.visible(6_000, CoachContext(6_000, mode, stuck), mark, "G")
    fun sheet() = ladder.sheetFor(prompt, { prompt.presentation }, { baseFacts.copy(hintSteps = accepted.size) },
        GuidanceTable(3), HintWords(), labels, accepted::add)
    fun actions() = ladder.buttons(prompt, { baseFacts.copy(hintSteps = accepted.size) },
        { d, n -> "$d/$n" }, { error("Place") }, {}, "O", {}) {
        check(ladder.restore(prompt, 8, 3) == null)
        visit()
        accepted.add(it)
    }
    val old = checkNotNull(actions().single().activate)
    val stale = checkNotNull(sheet()?.request)
    visit()
    check(!frame(Guidance.Off, 3))
    old()
    stale()
    check(accepted.isEmpty() && heard.isEmpty() && book.known().isEmpty())
    val visual = checkNotNull(sheet()?.request)
    val next = actions().single()
    check(next.label == "1/1")
    val press = checkNotNull(next.activate)
    press()
    visual()
    press()
    old()
    check(!frame(Guidance.Light, 1) && frame(Guidance.Light, 2))
    check(!frame(Guidance.Off, 3) && !frame(Guidance.Full, 3))
    check(allowance.missLimit == 6 && allowance.offerByDelay(5_000))
    val delay = ToolFallback.AfterDelay(checkNotNull(allowance.optionsDelayMs))
    ladder = checkNotNull(ladder.restore(prompt, 8, 3, delay))
    var wait = 5_000L
    fun options() = ladder.buttons(prompt, { baseFacts.copy(waitingMs = wait, hintSteps = accepted.size) },
        { d, n -> "$d/$n" }, { error("Place") }, {}, "O", {}) { error("Stale receipt") }
    val revoked = checkNotNull(options().single().activate)
    wait--
    revoked()
    wait++
    revoked()
    check(options().single().label == "2/2")
    val restored = checkNotNull(ladder.restore(prompt, 8, 3, ToolFallback.Never))
    check(accepted.single() == HintTaken(8, 3, 0, HintType.Kind))
    check(restored.view(baseFacts.copy(hintSteps = 1))?.line == HintWords().kind(KindWord.WrittenLine))
    check(starts == 1 && heard == listOf("M\nG") && book.known() == setOf(prompt.primary))
    player.forget(book)
}

fun main() {
    val dir = Files.createTempDirectory("guidance-test").toFile()
    try {
        val book = SkillBook(dir, "T")
        val mark = CoachMark("M", CoachBounds(0, 0, 10, 10))
        for (order in listOf(false, true)) {
            settingsDuringPlace(SkillBook(dir.resolve("place-$order"), "T"), order)
            transferDuringLaunch(SkillBook(dir.resolve("launch-$order"), "T"), order)
            profileReplacement(SkillBook(dir.resolve("a$order"), "T"), SkillBook(dir.resolve("b$order"), "T"), mark, order)
            for (committed in listOf(false, true)) {
                val test = dir.resolve("receipt-$order-$committed")
                failedHint(SkillBook(test.resolve("failed"), "T"), order, committed)
                interruptedHint(SkillBook(test.resolve("a"), "T"), SkillBook(test.resolve("b"), "T"), order, committed)
            }
        }
        for (at in 1..2) acceptedDuringLabel(SkillBook(dir.resolve("label-$at"), "T"), at)
        changedReader(book, mark)
        settingsReader(book, mark)
        settingsHint(book, mark)
        foreignPlayer(book, SkillBook(dir.resolve("other"), "T"))
        exercise(book, mark)
        resetDuringCallback(book, mark)
        book.record(Skill.Search, SkillEvent.DoneUnaided)
        val page = TipsPage()
        check(page.open(book) { TipsPage.Words(it.name, "G") })
        check(page.rows.map { tipDescription(it.words.name, it.words.description) } == listOf("Search\nG"))
        dismissalAndReplay(book, mark)
    } finally {
        dir.deleteRecursively()
    }
    println("P40.22 presenter transfer · 2 orders, each 1 failed old launch, 1 fresh app, 1 Options, 1 assisted Search")
    println("P40.22 failed hint · 2 retries, 2 lost acknowledgements, each 1 app, 1 Options, 1 assisted Search")
    println("P40.22 settings during Place · 2 orders, each 1 app, 1 new Options receipt, 1 choice, 1 assisted Search")
    println("P40.22 label interruption · first and last, each 1 Kind, current 2/2, 1 assisted Search")
    println("P40.22 synthetic · 5999/6000, 8 settings visits, 1 bound hint, 4-step ladder, 4 nested resets, 1 known tip")
    println("P40.22 profile switch and return · 2 input orders, each 1 Kind hint, 1 assisted Search skill")
    println("P40.22 interrupted receipt · 2 input orders × 2 switch points, each 1 Kind hint, 1 assisted Search skill")
}

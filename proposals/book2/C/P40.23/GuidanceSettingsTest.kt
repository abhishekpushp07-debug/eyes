package studio.ui.hub

import java.nio.file.Files
import studio.script.model.Skill
import studio.surfaces.guide.CoachContext
import studio.surfaces.guide.CoachPolicy
import studio.surfaces.guide.Guidance
import studio.ui.hub.comfort.*
import studio.ui.hub.settings.SettingAction
import studio.ui.hub.settings.SettingRow
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.SkillBook
import studio.ui.phone.guide.SkillEvent

private fun SettingRow.pressGuidance() = (activate as SettingAction).perform()

private fun guidanceControls() {
    data class Visit(val id: Int)
    var current: Visit? = null
    val lost = IllegalStateException("Unconfirmed write")
    val writes = mutableListOf<GuideChoice>()
    lateinit var settings: GuidanceSettings
    lateinit var visible: List<SettingRow>
    var refuse = true
    settings = GuidanceSettings({ current }, { token, next ->
        check(token === current && !visible.last().pressGuidance())
        if (refuse) false else {
            writes += next
            if (writes.size == 1) {
                visible = settings.rows(GuideChoice.Full)
                check(!visible.first().pressGuidance())
                throw lost
            }
            true
        }
    }, { error("Unexpected replay") })
    check(settings.rows(GuideChoice.Full).isEmpty())
    current = Visit(1)
    val stale = settings.rows(GuideChoice.Full)
    current = Visit(1)
    check(!stale.first().pressGuidance() && !stale.last().pressGuidance())
    visible = settings.rows(GuideChoice.Full)
    check(!visible.first().pressGuidance() && writes.isEmpty())
    refuse = false
    val old = visible
    check(runCatching { old.first().pressGuidance() }.exceptionOrNull() === lost)
    check((old + visible).none { it.pressGuidance() } && writes == listOf(GuideChoice.Light))

    val explanations = mutableSetOf<String>()
    for (start in listOf(GuideChoice.Light, GuideChoice.Off, GuideChoice.Full)) {
        val sheet = ComfortSheet({ false }, start, null) { InstallWrite.Saved }
        val edits = checkNotNull(sheet.view(null, null, null)).edits
        visible = settings.rows(edits.guidance)
        val control = visible.first()
        check(visible.size == 2 && control.value == start.name && explanations.add(control.effect))
        check(control.editKey === old.first().editKey && control.editKey !== visible.last().editKey)
        check(control.pressGuidance() && !control.pressGuidance() && !visible.last().pressGuidance())
    }
    check(writes == listOf(GuideChoice.Light, GuideChoice.Off, GuideChoice.Full, GuideChoice.Light))
}

private fun openQuestion(book: SkillBook, peer: SkillBook) {
    val player = ReturningPlayer(true, emptySet()) { error("Import") }
    val prompt = player.open(book, Skill.Search)
    val skills = Skill.entries
    for (skill in skills) {
        if (skill != prompt.primary) book.record(skill, SkillEvent.Demonstrated)
        if (skill.ordinal % 2 == 0) book.record(skill, SkillEvent.DoneUnaided)
        book.record(skill, SkillEvent.Missed)
    }
    peer.record(Skill.Search, SkillEvent.Demonstrated)
    val peerBefore = peer.progress(Skill.Search)
    var starts = 0
    val policy = CoachPolicy { starts++ }
    var choice = GuideChoice.Light
    fun frame(): Boolean {
        val mode = when (choice) {
            GuideChoice.Full -> Guidance.Full
            GuideChoice.Light -> Guidance.Light
            GuideChoice.Off -> Guidance.Off
        }
        return policy.visible(CoachContext(6_000, mode, stuck = 2), prompt.available, prompt.returning) {
            prompt.claim(2)
        }
    }
    check(frame() && starts == 1)
    val before = skills.associateWith(book::progress)
    check(skills.none(book::firstTime) && before.values.all { it.shown })
    var opening: Any? = null
    fun apply(token: Any, replay: Boolean): Boolean {
        if (token !== opening || !prompt.returnFromSettings(token, replay)) return false
        opening = null
        return true
    }
    val settings = GuidanceSettings({ opening }, { token, next ->
        apply(token, false).also { if (it) choice = next }
    }, { apply(it, true) })
    fun open(): List<SettingRow> {
        opening = checkNotNull(prompt.openSettings())
        return settings.rows(choice)
    }
    val first = open()
    check(first.first().pressGuidance() && choice == GuideChoice.Off)
    check(prompt.active && !frame() && starts == 1 && skills.associateWith(book::progress) == before)
    val next = open()
    check(!first.last().pressGuidance() && next.last().pressGuidance() && !next.last().pressGuidance())
    check(skills.all(book::firstTime) && book.known() == skills.toSet())
    check(skills.all { book.progress(it) == before.getValue(it).copy(shown = false) })
    check(peer.progress(Skill.Search) == peerBefore && !peer.firstTime(Skill.Search))
    check(!prompt.available && !player.open(book, Skill.Search).firstUse)
    println("P40.23 Off on next evaluation, 1 mark, ${skills.size} replay flags, completion and misses preserved")
}

private fun lostReplay(root: java.io.File) {
    data class Owner(val slot: Int = 1)
    val first = Owner()
    val second = Owner()
    var selected = first
    fun folder() = root.resolve(if (selected === first) "first" else "second")
    fun book() = SkillBook(folder(), "T")
    fun choice() = GuideChoice.valueOf(folder().resolve("choice").readText())
    for (owner in listOf(first, second)) {
        selected = owner
        book().record(Skill.Search, SkillEvent.DoneUnaided)
        book().record(Skill.Search, SkillEvent.Missed)
        folder().resolve("choice").writeText(GuideChoice.Light.name)
    }
    book().record(Skill.Search, SkillEvent.Demonstrated)
    val peerBefore = book().progress(Skill.Search)
    selected = first
    val player = ReturningPlayer(true, emptySet()) { error("Import") }
    val prompt = player.open(book(), Skill.Search)
    check(prompt.claim(2) && !prompt.firstUse && book().progress(Skill.Search) == peerBefore)
    val original = checkNotNull(prompt.openSettings())
    var opening = original
    val lost = IllegalStateException("Replay reply lost")
    lateinit var controls: GuidanceSettings
    lateinit var premature: List<SettingRow>
    lateinit var result: ReplayResult
    var resets = 0
    controls = GuidanceSettings({ opening }, { token, next ->
        check(token === opening)
        folder().resolve("choice").writeText(next.name)
        true
    }, { token ->
        check(selected === first && token === original && prompt.returnFromSettings(token, true))
        result = ReplayResult(token)
        resets++
        check(prompt.active && !prompt.available && !prompt.claim(3))
        opening = checkNotNull(prompt.openSettings())
        premature = controls.rows(choice())
        throw lost
    }, player = { selected })

    val initial = controls.rows(choice())
    check(runCatching { initial.last().pressGuidance() }.exceptionOrNull() === lost)
    check((initial + premature).none { it.pressGuidance() })
    check(prompt.returnFromSettings(opening, false) && !prompt.claim(3))
    player.storyReset()
    fun display(owner: Owner): List<SettingRow> {
        selected = owner
        opening = Any()
        return controls.rows(choice())
    }
    val peer = display(second)
    check(!controls.reconcileReplay(original, opening) { error("Wrong player") })
    check(peer.first().pressGuidance() && choice() == GuideChoice.Off)
    val returned = display(first)
    val stale = opening
    val repeated = display(first)
    check(initial.map { it.spoken } == repeated.map { it.spoken })
    check((returned + repeated).none { it.pressGuidance() })
    check(!controls.reconcileReplay(original, stale) { error("Wrong readback opening") })
    check(!controls.reconcileReplay(stale, opening) { error("Wrong replay opening") })
    check(!controls.reconcileReplay(original, opening) { null })
    check(runCatching { controls.reconcileReplay(original, opening) { throw lost } }.exceptionOrNull() === lost)
    check(!controls.reconcileReplay(original, opening) {
        display(second)
        display(first)
        result
    })
    val blocked = controls.rows(choice())
    check(blocked.none { it.pressGuidance() })
    check(controls.reconcileReplay(original, opening) {
        check(!controls.reconcileReplay(original, opening) { error("Nested readback") })
        check(!prompt.active && !prompt.claim(3) && choice() == GuideChoice.Light)
        result.takeIf {
            book().firstTime(Skill.Search) && book().progress(Skill.Search) == peerBefore.copy(shown = false)
        }
    })
    check(!controls.reconcileReplay(original, opening) { error("Duplicate readback") })
    check(blocked.none { it.pressGuidance() } && controls.rows(choice()).first().pressGuidance())
    check(display(second).first().value == "Off" && book().progress(Skill.Search) == peerBefore)
    check(display(first).first().value == "Off" && book().progress(Skill.Search) == peerBefore.copy(shown = false))
    check(!player.open(book(), Skill.Search).firstUse && resets == 1)
    println("P40.23 1 lost replay, 1 reset, 0 repeated claims, 2 reopened players, done and misses preserved")
}

private fun lateResult() {
    data class Visit(val id: Int = 0)
    var opening = Visit()
    val lost = IllegalStateException("Missing replay result")
    val results = mutableListOf<ReplayResult>()
    var levels = 0
    val settings = GuidanceSettings({ opening }, { token, _ ->
        check(token === opening)
        levels++
        true
    }, { token ->
        check(token === opening)
        results += ReplayResult(token)
        throw lost
    })
    fun rows() = settings.rows(GuideChoice.Light)
    fun reset(): Visit {
        val original = Visit()
        opening = original
        check(runCatching { rows().last().pressGuidance() }.exceptionOrNull() === lost)
        opening = Visit()
        return original
    }
    val first = reset()
    val old = results.single()
    check(settings.reconcileReplay(first, opening) { old })
    val second = reset()
    check(first == second && first !== second)
    val waiting = rows()
    check(!settings.reconcileReplay(first, opening) { error("Late request") })
    check(!settings.reconcileReplay(second, opening) { old })
    check(!settings.reconcileReplay(second, opening) { ReplayResult(second.copy()) })
    check(!settings.reconcileReplay(second, opening) {
        rows()
        results.last()
    })
    val refreshed = rows()
    check((waiting + refreshed).none { it.pressGuidance() } && results.size == 2 && levels == 0)
    check(settings.reconcileReplay(second, opening) { results.last() })
    check(refreshed.none { it.pressGuidance() } && rows().first().pressGuidance())
    check(results.size == 2 && levels == 1)
    println("P40.23 2 unresolved resets in sequence, stale result and interrupted publication blocked, 1 fresh edit")
}

private fun lostPublication(root: java.io.File, committed: Boolean) {
    val first = Any()
    val peer = Any()
    var owner = first
    val request = Any()
    var opening = request
    fun folder() = root.resolve(if (owner === first) "first" else "peer")
    fun book() = SkillBook(folder(), "T")
    fun level() = folder().resolve("choice")
    fun choice() = GuideChoice.valueOf(level().readText())
    for (player in listOf(peer, first)) {
        owner = player
        book().record(Skill.Search, SkillEvent.DoneUnaided)
        book().record(Skill.Search, SkillEvent.Missed)
        book().record(Skill.Search, SkillEvent.Demonstrated)
        level().writeText(GuideChoice.Light.name)
    }
    val before = book().progress(Skill.Search)
    var attempts = 0
    var clears = 0
    val lost = IllegalStateException("Missing acknowledgement")
    val settings = GuidanceSettings({ opening }, { token, next ->
        check(token === opening && next == GuideChoice.Off)
        level().writeText(next.name)
        true
    }, { token ->
        check(owner === first && token === opening)
        attempts++
        if (committed || attempts == 2) {
            book().showAgain()
            clears++
        }
        if (attempts == 1) throw lost
        true
    }, { owner })
    fun rows() = settings.rows(choice())
    val initial = rows()
    check(runCatching { initial.last().pressGuidance() }.exceptionOrNull() === lost)
    opening = Any()
    val blocked = rows()
    val stale = (initial + blocked).toMutableList()
    fun recover(deliver: (List<SettingRow>) -> Boolean) = settings.reconcileReplay(request, opening, deliver) {
        check(owner === first && book().progress(Skill.Search) == before.copy(shown = !committed))
        ReplayResult(request, choice())
    }
    check(!settings.reconcileReplay(request, opening, { error("Missing saved choice") }) { ReplayResult(request) })
    check(runCatching {
        recover {
            stale.addAll(it)
            throw lost
        }
    }.exceptionOrNull() === lost)
    check(stale.none { it.pressGuidance() })
    check(!recover {
        stale.addAll(it)
        false
    })
    check(stale.none { it.pressGuidance() })
    lateinit var replaced: List<SettingRow>
    check(!recover {
        stale.addAll(it)
        owner = peer
        opening = Any()
        replaced = rows()
        true
    })
    check(replaced.map { it.spoken } == blocked.map { it.spoken } && replaced.first().pressGuidance())
    check(choice() == GuideChoice.Off && book().progress(Skill.Search) == before)
    owner = first
    opening = Any()
    stale.addAll(rows())
    check(stale.none { it.pressGuidance() })
    lateinit var current: List<SettingRow>
    check(recover {
        current = it
        check(it.none { row -> row.pressGuidance() })
        true
    })
    check(current.first().value == "Light" && attempts == 1 && stale.none { it.pressGuidance() })
    if (committed) check(current.first().pressGuidance()) else check(current.last().pressGuidance())
    check(current.none { it.pressGuidance() } && clears == 1 && attempts == (if (committed) 1 else 2))
    check(choice() == (if (committed) GuideChoice.Off else GuideChoice.Light))
    check(book().progress(Skill.Search) == before.copy(shown = false) && book().firstTime(Skill.Search))
    println("P40.23 committed=$committed, 3 lost publications, 2 reopened players, $attempts attempts, 1 clear")
}

fun main() {
    guidanceControls()
    lateResult()
    val dir = Files.createTempDirectory("guidance-settings-").toFile()
    try {
        openQuestion(SkillBook(dir.resolve("A"), "T"), SkillBook(dir.resolve("B"), "T"))
        lostReplay(dir)
        for (committed in listOf(false, true)) lostPublication(dir.resolve("publish-$committed"), committed)
    } finally {
        dir.deleteRecursively()
    }
    println("P40.23 3 defaults, 1 refusal, 1 lost acknowledgement, stale and nested edits blocked, 2 players")
}

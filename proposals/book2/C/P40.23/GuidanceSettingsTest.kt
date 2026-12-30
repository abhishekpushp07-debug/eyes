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

fun main() {
    guidanceControls()
    val dir = Files.createTempDirectory("guidance-settings-").toFile()
    try {
        openQuestion(SkillBook(dir.resolve("A"), "T"), SkillBook(dir.resolve("B"), "T"))
    } finally {
        dir.deleteRecursively()
    }
    println("P40.23 3 defaults, 1 refusal, 1 lost acknowledgement, stale and nested edits blocked, 2 players")
}

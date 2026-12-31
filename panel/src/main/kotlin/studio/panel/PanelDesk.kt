package studio.panel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import studio.engine.session.SessionNotice
import studio.engine.session.SessionState
import studio.script.model.seal.BuildMark
import java.io.File
import java.io.IOException

/**
 * Everything the panel does on one phone, for one player and one title. It is the only writer of his files, and all of
 * them lie in [folder]: taking the folder away takes the panel away. Two people who play on one phone with two
 * invitations have a drawer each in it. Without his yes to the counts nothing that he does is written. A disk that is
 * full costs the panel a line and never the player his evening.
 *
 * Call it from one thread that is not the one that draws. [page] and [line] may be read from anywhere.
 */
public class PanelDesk(
    private val folder: File,
    mark: BuildMark,
    private val place: PlayedLine,
    private val now: () -> PanelNow,
) {
    private val drawer = File(folder, mark.value)
    private val file = File(drawer, "page.jsonl")
    private val notes = File(drawer, "words.jsonl")
    private val pause = File(drawer, "pause.json")
    private val tapped = File(drawer, "tapped.json")
    private val seen = File(drawer, "replies.jsonl")
    private val fallen = File(drawer, "fell")
    private val current = MutableStateFlow(load(mark))
    private val shown = MutableStateFlow<PanelLine?>(null)
    private val onDisk = MutableStateFlow(true)
    private val lying = MutableStateFlow<PanelLine?>(null)
    private var at: PanelLine? = null
    private var watch = watch()
    private var gone = false
    private var look: List<Any?> = emptyList()
    private var noticed: SessionNotice? = null
    private var putAway: List<String> = seen.textOrNull()?.lines().orEmpty()

    /** A tap that he can still take back. */
    private var held: PanelRecord.Lost? = null

    /** What broke, until there is a line again at which it can be written down. */
    private var broken: List<BrokenHow> = listOf(BrokenHow.FELL).filter { fallen.isFile }

    /** All that is known about him, words that are not ticked included. */
    public val page: StateFlow<PanelFile> = current.asStateFlow()

    /** Where he is now, so that a tap can hold the line of its own moment. Before the first line it is the opening. */
    public val line: StateFlow<PanelLine?> = shown.asStateFlow()

    /** Whether all he said lies on the disk. While it is full, nobody may tell him that something is noted. */
    public val kept: StateFlow<Boolean> = onDisk.asStateFlow()

    /** The line of the tap that he can still take back, as soon as it lies on the disk. */
    public val noted: StateFlow<PanelLine?> = lying.asStateFlow()

    /** The ring, the questions and the counts are there only for somebody who wants to be counted. */
    public val counts: Boolean get() = current.value.yes.counts != null

    private val records get() = current.value.records

    init {
        held = tapped.read(PanelRecord.Lost.serializer())
        settle()
    }

    private fun load(mark: BuildMark): PanelFile {
        val known = file.textOrNull()?.let(PanelFile::read)?.takeIf { it.mark == mark }
        // Without its first line nobody can read a page, and what is written behind it would be lost as well.
        if (known == null && file.isFile) file.putAside()
        val page = known ?: PanelFile(mark)
        return page.copy(
            words = notes.textOrNull()?.let(PanelFile::readWords).orEmpty(),
            paper = page.paper.copy(aside = drawer.asides().isNotEmpty()),
        )
    }

    private fun watch() = PanelWatch(current.value.records, place, now, ::write)

    public fun agree(yes: PanelYes) {
        if (gone || yes.copy(day = null) == current.value.yes.copy(day = null)) return
        val today = yes.copy(day = now().day)
        val before = current.value.yes
        current.value = current.value.copy(yes = today)
        append(file, PanelFile.lineFor(today))
        val each = listOf(PanelYes::promise, PanelYes::counts, PanelYes::road)
        if (each.any { it(before) != null && it(today) == null }) file.letGo(pageText())
    }

    public fun see(state: SessionState) {
        if (gone) return
        val next = listOf(state.episode, state.playback, state.view.revealed, state.interaction?.index)
        if (next != look) {
            at = place.of(state)
            shown.value = at ?: place.opening(state)
        }
        look = next
        watch.see(state)
        if (state.notice != noticed) broken = broken + listOfNotNull(state.notice?.how())
        noticed = state.notice
        at?.let(::broke)
    }

    /** The app fell over the last time. Only the next look at the story can say where that was. */
    public fun fell() {
        if (counts) attempt { fallen.replace("") }
    }

    private fun broke(at: PanelLine) {
        if (broken.isEmpty()) return
        for (how in broken) write(PanelRecord.Broken(at, now().day, how))
        broken = emptyList()
        fallen.delete()
    }

    private fun SessionNotice.how() =
        when (this) {
            SessionNotice.EPISODE_RESTARTED_BY_UPDATE -> BrokenHow.RESTARTED
            SessionNotice.RESTORED_FROM_BACKUP -> BrokenHow.BACKUP
        }

    public fun hear(cue: String): Unit = watch.hear(cue)

    /** The app goes away: he may come back in a minute or never. */
    public fun leave() {
        val open = watch.leave(earlier = paused())?.takeIf { counts && !gone } ?: return
        attempt { pause.replace(Json.encodeToString(PanelPause.serializer(), open)) }
    }

    /** He is here again. Only now can be said whether he had stopped. */
    public fun back() {
        paused()?.let(watch::back)
        pause.delete()
        if (!onDisk.value) attempt {}
    }

    private fun paused(): PanelPause? = pause.read(PanelPause.serializer())

    /**
     * He taps the ring. The app may be ended in the same second, so the tap lies on the disk before he lifts his finger
     * again, and the next start writes it down. Until it is [lost] he can add a reason, and null takes it back: also
     * what he said at this line earlier.
     */
    public fun tap(
        at: PanelLine?,
        why: LostWhy? = null,
    ) {
        if (!counts || gone) return
        val before = (listOfNotNull(held) + records.filterIsInstance<PanelRecord.Lost>()).firstOrNull { it.at == at }
        val tap = at?.let { PanelRecord.Lost(it, before?.day ?: now().day, why ?: before?.why) }
        held = tap
        attempt(::writeTap)
        if (records.any { it == before }) keep(records.filter { it != before })
    }

    /** The tap can no longer be taken back. */
    public fun lost(
        at: PanelLine,
        why: LostWhy?,
    ) {
        tap(at, why)
        settle()
    }

    /** The tap leaves the disk only when the page has it. */
    private fun settle() {
        held?.let { tap ->
            // The app may have been ended between the two steps of a second tap at one line.
            val earlier = records.filter { it is PanelRecord.Lost && it.at == tap.at && it != tap }
            if (earlier.isNotEmpty()) keep(records - earlier.toSet())
            write(tap)
        }
        held = null
        attempt(::writeTap)
    }

    private fun writeTap() {
        val tap = held
        if (tap == null) tapped.delete() else tapped.replace(Json.encodeToString(PanelRecord.Lost.serializer(), tap))
        lying.value = tap?.at
    }

    /** One of the three questions about an episode that is over. No [answer] means he passed it by. */
    public fun answered(
        at: PanelLine,
        question: AfterQuestion,
        answer: AfterAnswer?,
    ): Unit = write(PanelRecord.Answer(at, now().day, question, answer))

    /** What is still to be asked about this episode. Nobody is asked anything twice, and nobody who said no at all. */
    public fun open(at: PanelLine): List<AfterQuestion> {
        val asked =
            current.value.records
                .filterIsInstance<PanelRecord.Answer>()
                .filter { it.at.season == at.season && it.at.episode == at.episode }
                .map { it.question }
        return if (counts && !gone) AfterQuestion.entries - asked.toSet() else emptyList()
    }

    /** His own words. They stay here until he ticks them. An empty text takes back what he wrote. */
    public fun say(words: PanelWords) {
        if (gone) return
        val (before, others) = current.value.words.partition { it.at == words.at }
        val all = if (words.text.isBlank()) others else others + words
        current.value = current.value.copy(words = all)
        attempt(::writeWords)
        if (words.text.isBlank() || (!words.ticked && before.any { it.ticked })) notes.letGo(wordsText())
    }

    private fun writeWords() = notes.replace(wordsText())

    private fun wordsText() = current.value.words.joinToString("", transform = PanelFile::lineFor)

    /** The replies of this build to what he himself said or wrote, except those he has read. */
    public fun replies(build: List<PanelReply>): List<PanelReply> {
        val (records, words) = current.value.run { records to words }
        return build.filter { reply ->
            reply.key() !in putAway && (records.any { reply.answers(it) } || words.any { reply.answers(it) })
        }
    }

    public fun read(reply: PanelReply) {
        putAway = putAway + reply.key()
        attempt(::writeSeen)
    }

    private fun writeSeen() {
        if (putAway.isNotEmpty()) seen.replace(putAway.joinToString("\n"))
    }

    /** Takes back what was written down about his playing. His yeses and his own words stay. */
    public fun erase() {
        current.value = current.value.copy(paper = PanelPaper(skipped = NONE))
        keep(emptyList())
        file.letGo(pageText())
        watch = watch()
        held = null
        lying.value = null
        for (open in listOf(pause, fallen, tapped) + drawer.asides()) open.delete()
    }

    /** The file only grows, but for what he takes back. */
    private fun keep(records: List<PanelRecord>) {
        current.value = current.value.copy(records = records)
        attempt(::writePage)
    }

    /** His page for the writer: what he can read himself, without the words he has not ticked, and the day of today. */
    public fun handOver(): String = current.value.text(handed = now().day)

    private fun writePage() = file.replace(pageText())

    private fun pageText() = current.value.copy(words = emptyList()).text()

    /** He leaves the panel. Nothing can be written any more. True when nothing of it is left on this phone. */
    public fun forget(): Boolean {
        gone = true
        current.value = PanelFile(current.value.mark)
        shown.value = null
        return folder.deleteRecursively()
    }

    private fun write(record: PanelRecord) {
        val text = current.value.lineFor(record)?.takeUnless { gone || record in current.value.records } ?: return
        current.value = current.value.copy(records = current.value.records + record)
        append(file, text)
    }

    private fun append(
        target: File,
        text: String,
    ) {
        val whole = target == file && !(onDisk.value && file.isFile)
        attempt {
            drawer.mkdirs()
            if (whole) writePage() else target.appendText(text)
        }
    }

    private fun File.letGo(text: String) {
        if (!onDisk.value) shrinkTo(text)
    }

    /** On a full disk the page in memory goes on, and the next time everything that is missing is written first. */
    private fun attempt(work: () -> Unit) {
        if (gone) return
        onDisk.value =
            try {
                if (!onDisk.value) for (part in listOf(::writePage, ::writeWords, ::writeTap, ::writeSeen)) part()
                work()
                true
            } catch (_: IOException) {
                false
            }
    }

    /** Another sentence at the same line is another reply. */
    private fun PanelReply.key() = "${at.season}/${at.episode}/${at.line}/${at.edition}/${text.hashCode()}"

    private companion object {
        const val NONE = 0
    }
}

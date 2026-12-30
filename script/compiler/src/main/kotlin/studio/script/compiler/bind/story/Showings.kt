package studio.script.compiler.bind.story

import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.opening
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.words
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.LockDef.Door
import studio.script.model.story.Photo
import studio.script.model.story.StoryLine
import studio.script.model.story.thing

private const val SAME = 0
private val earlier = compareBy(StoryLine::episode, StoryLine::pc)

internal fun StoryLine.isBefore(line: StoryLine): Boolean = earlier.compare(this, line) < SAME

/**
 * Every line that puts a thing before the player, in the whole season. What lies behind a lock is shown by the question
 * that opens it, so one rule serves for all: a clue must be shown before the question, and nothing behind it may be.
 */
internal class Showings(
    private val input: SeasonInput,
) {
    val stories: Map<Int, PhoneStory> =
        input.episodes.associate {
            it.pack.header.episode to
                PhoneStory(it, input.first(it))
        }
    val files: FileDeclarations? = input.source.fileDeclarations().getOrNull()

    /** Whether the player has read all of it, whatever road brought him to [line]. */
    fun surely(
        target: Target,
        line: StoryLine,
    ): Boolean {
        val parts = target.parts()
        return if (parts.isEmpty()) of(target).any { it.surely(line) } else parts.all { surely(it, line) }
    }

    fun of(target: Target): List<StoryLine> =
        when (target) {
            is Target.Message -> messages(target.thread, target.fragment)
            is Target.Thread -> messages(target.id)
            is InfoTarget -> messages(target.thread)
            is Target.Pin -> grants(target.id)
            else -> (target.thing() as? Target.File)?.let { gated(it.id) + sent(it.id) + shelved(it.id) }.orEmpty()
        }

    /** The lines that show it to him on [phone] though all these [doors] stay shut. */
    fun past(
        doors: Collection<Door>,
        id: AssetId,
        phone: PhoneId?,
    ): List<StoryLine> {
        val folders = doors.filterIsInstance<Door.Folder>().map { it.id }
        val albums = doors.filterIsInstance<Door.Album>().map { it.id }
        val folder =
            files
                ?.byId
                ?.get(id)
                ?.details
                ?.folder
        val paper = if (folder in folders) emptyList() else gated(id)
        val picture = shelved(id) { (phone == null || it.phone == phone) && it.album !in albums }
        return paper + picture + sent(id).filter { stories.getValue(it.episode).hand(it.pc)?.phone == phone }
    }

    /** What nobody reaches while [door] stays shut. An old conversation is a paper of its folder. */
    fun behind(
        door: Door,
        story: PhoneStory,
    ): Set<Target> =
        when (door) {
            // Its messages may shine as notices, and its pictures may have been sent to somebody.
            is Door.Phone -> {
                emptySet()
            }

            is Door.Folder -> {
                val papers = files?.files.orEmpty().filter { it.details.folder == door.id }
                val chats =
                    papers.filter { it.link.key == OLD_CHAT }.mapNotNull {
                        ThreadId
                            .of(
                                it.link.value,
                            ).getOrNull()
                    }
                papers.mapTo(mutableSetOf<Target>()) { Target.File(it.id) } + chats.map { Target.Thread(it) }
            }

            is Door.Album -> {
                val photos =
                    story.episode.tables
                        .of(photoRows)
                        ?.value
                        ?.photos
                        .orEmpty()
                photos.filter { it.album == door.id }.mapTo(mutableSetOf()) { Target.File(it.asset) }
            }
        }

    fun place(line: StoryLine): String {
        if (line.pc < FIRST) return "from the beginning of episode ${line.episode}"
        val ref = stories.getValue(line.episode).ref(line.pc)
        return "at ${ref.file.substringAfterLast('/')} line ${ref.line}"
    }

    fun line(
        story: PhoneStory,
        pc: Int,
    ): StoryLine = line(story.episode.pack.header.episode, pc)

    /** Everything that is not a picture is read like a paper, and costs like one. */
    fun isPaper(id: AssetId): Boolean =
        files
            ?.byId
            ?.get(id)
            ?.link
            ?.key
            .let { it != null && it != "image" }

    private fun StoryLine.surely(line: StoryLine): Boolean {
        val story = stories.getValue(episode)
        return when {
            episode < line.episode -> story.always(pc, story.ops.size)
            episode == line.episode -> story.always(pc, line.pc)
            else -> false
        }
    }

    /** What was said before the story is shown by every file that holds the old conversation, and by nothing else. */
    private fun messages(
        thread: ThreadId,
        words: String? = null,
    ): List<StoryLine> =
        input.tree.opening(Target.Thread(thread), files)?.flatMap(::gated) ?: input.tree.episodes.flatMap { episode ->
            episode.ast
                ?.items
                .orEmpty()
                .filterIsInstance<Item.Message>()
                .filter { (input.tree.resolved.contexts[it.ref] as? Context.InThread)?.id == thread }
                .filter { words == null || episode.words(it) == words }
                .mapNotNull { played(episode.number, it.ref) }
        }

    private fun grants(pin: PinId): List<StoryLine> =
        stories.flatMap { (episode, story) ->
            story.ops.indices
                .filter { (story.ops[it] as? Op.Grant)?.pin == pin }
                .map { line(episode, it) }
        }

    /** Where the player first reads the name of a folder or album: its list has it as soon as it holds something. */
    fun names(
        story: PhoneStory,
        door: Door,
    ): List<StoryLine> =
        when (door) {
            is Door.Phone -> {
                emptyList()
            }

            is Door.Folder -> {
                files
                    ?.files
                    .orEmpty()
                    .filter { it.details.folder == door.id }
                    .flatMap { it.opened() }
            }

            is Door.Album -> {
                story.episode.tables
                    .of(photoRows)
                    ?.value
                    ?.photos
                    .orEmpty()
                    .filter { it.album == door.id }
                    .map { line(story, it.after ?: PhoneStory.BEFORE) }
            }
        }

    private fun gated(id: AssetId): List<StoryLine> {
        val file = files?.byId?.get(id) ?: return emptyList()
        return file.opened().map { it.behind(Door.Folder(file.details.folder)) }
    }

    private fun FileEntry.opened(): List<StoryLine> =
        when (val gate = gate) {
            FileGate.Always -> {
                listOfNotNull(stories.keys.minOrNull()).map { line(it, PhoneStory.BEFORE) }
            }

            is FileGate.Pin -> {
                grants(gate.id)
            }

            is FileGate.Point -> {
                val episode = input.tree.episodes.firstOrNull { it.number == gate.episode }
                val item = episode?.let { Anchors(input.tree, it).at(gate.anchor, NOWHERE).getOrNull() }
                listOfNotNull(item?.let { played(gate.episode, it.ref) })
            }
        }

    private fun sent(id: AssetId): List<StoryLine> =
        input.tree.episodes.flatMap { episode ->
            episode.bindings.overrides.art.values
                .filter { id.value in it.assets }
                .mapNotNull { played(episode.number, it.item.ref) }
        }

    private fun shelved(
        id: AssetId,
        shown: (Photo) -> Boolean = { true },
    ): List<StoryLine> =
        input.episodes.flatMap { episode ->
            val rows =
                episode.tables
                    .of(photoRows)
                    ?.value
                    ?.photos
                    .orEmpty()
                    .filter { it.asset == id && shown(it) }
            rows.map { row ->
                line(episode.pack.header.episode, row.after ?: PhoneStory.BEFORE)
                    .behind(Door.Phone(row.phone))
                    .let { line -> row.album?.let { line.behind(Door.Album(it)) } ?: line }
            }
        }

    private fun StoryLine.behind(door: Door): StoryLine {
        val lock = stories.getValue(episode).locks.firstOrNull { it.before == door }
        return if (lock == null) this else copy(pc = maxOf(pc, lock.ask))
    }

    private fun played(
        episode: Int,
        ref: SourceRef,
    ): StoryLine? = stories[episode]?.pc(ref)?.let { line(episode, it) }

    private fun line(
        episode: Int,
        pc: Int,
    ) = StoryLine(input.tree.season.id, episode, pc)

    private companion object {
        const val FIRST = 0
        const val OLD_CHAT = "thread"
        val NOWHERE = SourceRef("files.toml", FIRST.inc())
    }
}

/** The phone that an episode begins with. The table that says so is made after the rules. */
private fun SeasonInput.first(episode: LoweredEpisode): Turn? {
    val notes = tree.episodes.firstOrNull { it.number == episode.pack.header.episode }?.story ?: return null
    return notes.notes<StoryNote.Phone>().firstNotNullOfOrNull { source.phones?.turn(it.note) }
}

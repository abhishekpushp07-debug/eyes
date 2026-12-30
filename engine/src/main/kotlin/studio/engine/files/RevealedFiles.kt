package studio.engine.files

import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.Status
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.TitleId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import java.util.concurrent.ConcurrentHashMap

/**
 * One immutable projection per save and branch. Only [visible] is for the app, and only [on] the phone in hand.
 * Rebuild by replaying the branch's acknowledged steps after loading a journal.
 */
internal class RevealedFiles private constructor(
    private val title: TitleId,
    private val directory: FileDirectory,
    private val pending: Set<FileVisibility>,
    private val phones: PhonesTable?,
    private val on: Set<PhoneId> = emptySet(),
    shut: Set<String> = emptySet(),
) {
    val visible: FileDirectory = directory.without(pending, shut, ::elsewhere)
    private val parts = ConcurrentHashMap<Pair<Set<PhoneId>, Set<String>>, RevealedFiles>()
    val complete: Boolean get() = pending.isEmpty()
    private val anchors = pending.filterIsInstance<FileVisibility.AtAnchor>().mapTo(mutableSetOf()) { it.pc }

    /** The gates that have opened so far. */
    val opened: Set<FileVisibility> get() = directory.files.mapTo(mutableSetOf()) { it.visibleFrom } - pending

    fun has(id: AssetId): Boolean = visible.files.any { it.id == id }

    private fun elsewhere(folder: String): Boolean = on.isNotEmpty() && phones?.deviceOfFolder(folder)?.id !in on

    /** Negative rows from a live chat are ordinary only when no file controls its seed history. */
    fun ordinarySeed(thread: ThreadDef): Boolean =
        thread.preexisting &&
            thread.kind != ThreadKind.ARCHIVE &&
            directory.files.none { (it.source as? FileContent.OldChat)?.id == thread.id }

    /**
     * The files on the phones in [held], all when none is named, and none from the folders in [shut]. Always the same
     * object for the same ones: pages compare it.
     */
    fun on(
        held: Set<PhoneId>,
        shut: Set<String>,
    ): RevealedFiles {
        val here = if (phones == null) emptySet() else held
        if (here.isEmpty() && shut.isEmpty()) return this
        return parts.getOrPut(here to shut) { RevealedFiles(title, directory, pending, phones, here, shut) }
    }

    fun watches(event: Emit.ItemAdded): Boolean = event.pc in anchors || event.item is Item.PinDrop

    /** Acknowledgments belong to this exact step. Execution alone does not imply presentation. */
    fun reveal(
        step: Step,
        displayedOperations: Set<Int>,
        revealed: Int,
    ): RevealedFiles {
        val world = step.world
        if (pending.isEmpty() || world.episode.title != title || world.status == Status.FAULTED) return this
        if (revealed !in BEFORE_FIRST..world.seq) return this
        val unlocked =
            pending.filterTo(mutableSetOf()) { gate ->
                step.reveals(gate, displayedOperations, revealed)
            }
        return if (unlocked.isEmpty()) this else RevealedFiles(title, directory, pending - unlocked, phones)
    }

    /** The lines of earlier evenings of this season at which a file opened, or did not. */
    fun before(now: EpisodeKey): Set<FileVisibility.AtAnchor> =
        pending.filterIsInstance<FileVisibility.AtAnchor>().filterTo(mutableSetOf()) {
            it.origin.season == now.season && it.origin.episode < now.episode
        }

    /** What he held on an earlier evening he still has. */
    fun keeping(opened: Set<FileVisibility>): RevealedFiles =
        if (pending.none(opened::contains)) this else RevealedFiles(title, directory, pending - opened, phones)

    companion object {
        private const val BEFORE_FIRST = 0

        fun start(title: TitlePack): RevealedFiles {
            val directory = title.files ?: FileDirectory(emptyList(), emptyList())
            val pending = directory.files.mapTo(mutableSetOf()) { it.visibleFrom }
            pending.remove(FileVisibility.Always)
            return RevealedFiles(title.manifest.id, directory, pending, PhonesTable.TABLE.of(title))
        }
    }
}

private fun Step.reveals(
    gate: FileVisibility,
    displayedOperations: Set<Int>,
    revealed: Int,
): Boolean {
    val key = world.episode
    return when (gate) {
        FileVisibility.Always -> {
            true
        }

        is FileVisibility.AtAnchor -> {
            gate.pc in displayedOperations && gate.pc in visited &&
                gate.origin == FileOrigin(key.season, key.episode)
        }

        is FileVisibility.Granted -> {
            gate.season == key.season && shows(gate, revealed)
        }
    }
}

private fun Step.shows(
    gate: FileVisibility.Granted,
    revealed: Int,
): Boolean {
    val granted = world.inventory.pins[gate.pin]?.grantedSeq ?: return false
    if (granted > revealed || emits.none { it is Emit.PinGranted && it.pin == gate.pin }) return false
    return emits.any { emit ->
        val drop = (emit as? Emit.ItemAdded)?.item as? Item.PinDrop
        drop != null && drop.pin == gate.pin && drop.seq == granted
    }
}

/**
 * A folder is listed once it holds something. A [shut] one shows its name, as a locked album does, and says nothing more.
 * One that lies [elsewhere] is not there at all.
 */
private fun FileDirectory.without(
    hidden: Set<FileVisibility>,
    shut: Set<String>,
    elsewhere: (String) -> Boolean,
): FileDirectory {
    val there = files.filterNot { it.visibleFrom in hidden || elsewhere(it.details.folder) }
    val used = there.mapTo(mutableSetOf()) { it.details.folder }
    return FileDirectory(folders.filter { it.id in used }, there.filterNot { it.details.folder in shut })
}

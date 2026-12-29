package studio.engine.bench

import studio.engine.director.RevealedWorld
import studio.engine.files.RevealedFiles
import studio.engine.phone.hasHeld
import studio.engine.query.FIRST_ARGUMENT_ROW
import studio.engine.query.shownName
import studio.engine.query.visiblePins
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.matches
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.SoundTable

internal fun TitleSession.revealedSound(frame: SessionState): SoundTable? {
    val files = fileProjection(frame) ?: return null
    val sound = SoundTable.of(frame.view.pack ?: return null)
    if (sound.benches.isEmpty() && sound.hours.isEmpty()) return sound
    val benches = sound.benches.associateBy { it.note }
    val brought = frame.view.broughtFiles()
    return SoundTable(brought.mapNotNull(benches::get), sound.hours.filter { frame.shows(it.source, files) })
}

/** What messages carried, each once, the earliest first. An old chat holds only text. */
internal fun RevealedWorld.broughtFiles(): Set<AssetId> = carriers().flatMapTo(linkedSetOf()) { it.carried() }

/** Who sent [note] first, under the name that the phone shows for them, and when. */
internal fun RevealedWorld.sent(note: AssetId): Bench.Sent? {
    val row = carriers().firstOrNull { note in it.carried() } ?: return null
    return raw.cast.shownName(row.from)?.let { Bench.Sent(it, row.at) }
}

private fun RevealedWorld.carriers(): List<Item.Bubble> =
    raw.cast.threads
        .filter { hasHeld(it.id) }
        .flatMap { items(OpContext.InThread(it.id)) }
        .filterIsInstance<Item.Bubble>()
        .sortedBy { it.seq }

private fun Item.Bubble.carried(): List<AssetId> = (body as? Body.Media)?.assets.orEmpty()

/** A kind of source that is missing here never shows its hour. */
private fun SessionState.shows(
    source: Target,
    files: RevealedFiles,
): Boolean =
    when (source) {
        is Target.Message -> showsMessage(source, files)
        is Target.Hotspot -> source.asset in view.broughtFiles()
        is Target.Pin -> source.id in visiblePins().held
        is Target.File -> files.has(source.id)
        is Target.Line -> files.has(source.file)
        is LogRowTarget -> files.has(source.file)
        else -> false
    }

private fun RevealedFiles.has(id: AssetId): Boolean = visible.files.any { it.id == id }

/** An old chat lies in its thread from the start, also while the file that holds it is still hidden. */
private fun SessionState.showsMessage(
    source: Target.Message,
    files: RevealedFiles,
): Boolean {
    val thread =
        view.raw.cast.threads
            .firstOrNull { it.id == source.thread && view.hasHeld(it.id) } ?: return false
    val opened = files.visible.files.any { (it.source as? FileContent.OldChat)?.id == thread.id }
    val first = if (opened || files.ordinarySeed(thread)) Int.MIN_VALUE else FIRST_ARGUMENT_ROW
    return view.items(OpContext.InThread(thread.id)).any {
        it is Item.Bubble && it.seq >= first && source.matches(Target.Message(thread.id, it.searchableText()))
    }
}

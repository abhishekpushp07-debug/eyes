package studio.engine.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.files.RevealedFiles
import studio.engine.query.filePage
import studio.engine.query.infoAt
import studio.engine.query.sameGroupInfo
import studio.engine.session.SessionState
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.pack.TitlePack

/** Renderer receipts, never the pack's inventory. Text is the displayed value, including localization. */
public sealed class DisplayedRow(internal val target: Target) {
    public class Pin(
        internal val context: Ctx,
        internal val drop: Item.PinDrop,
        internal val title: String,
        internal val description: String,
    ) : DisplayedRow(Target.Pin(drop.pin))

    public class Paper(
        internal val context: OpContext.InApp,
        internal val file: FileDef,
        internal val number: Int,
        internal val text: String,
    ) : DisplayedRow(Target.Line(file.id, number))

    public class Info(
        internal val page: VisibleInfo,
        internal val row: String,
        internal val text: String,
    ) : DisplayedRow(InfoTarget(page.page.thread, row))
}

/** Validate the captured projection on the search worker. Never infer navigation from a posting number. */
internal class DateHistory(
    val frame: SessionState,
    val grant: RevealedFiles,
    val rows: List<DisplayedRow>,
) {
    suspend fun visit(
        title: TitlePack,
        chats: Map<Ctx, List<Item>>,
        emit: (Location<Ctx>, String, Target) -> Unit,
    ) {
        val view = frame.view
        val pack = view.pack
        val counts = rows.groupingBy { it.target }.eachCount()
        val papers = rows.filterIsInstance<DisplayedRow.Paper>().map { it.file.id }.toSet()
        val lines = grant.visible.files.filter { it.id in papers && it.source is FileContent.Document }
            .filter { shown -> title.files?.files?.singleOrNull { it.id == shown.id } === shown }
            .associateBy({ it.id }, { it to pack?.filePage(it)?.passages })
        val pages = rows.filterIsInstance<DisplayedRow.Info>().map { it.page.page.thread }.distinct()
            .associateWith { thread -> pack?.let { view.raw.infoAt(it, thread, view.revealed) } }
        for ((index, row) in rows.withIndex()) {
            currentCoroutineContext().ensureActive()
            if (counts[row.target] != 1) continue
            when (row) {
                is DisplayedRow.Pin -> if (row.revealed(chats)) {
                    for (part in DisplayedText.pin(row.context, row.drop, row.title, row.description)) {
                        emit(Location(part.context, part.source.seq.toLong(), part.field), part.text, row.target)
                    }
                }
                is DisplayedRow.Paper -> {
                    val (file, passages) = lines[row.file.id] ?: continue
                    if (file !== row.file || row.number < 1) continue
                    val line = passages?.getOrNull(row.number - 1) ?: continue
                    if (line.first != row.target || line.second != row.text) continue
                    emit(Location(row.context, index.toLong(), SearchField.DOCUMENT_LINE), row.text, row.target)
                }
                is DisplayedRow.Info -> {
                    val thread = row.page.page.thread
                    if (!sameGroupInfo(row.page, pages[thread]) || row.page.target(row.row) != row.target) continue
                    emit(Location(OpContext.InThread(thread), index.toLong(), SearchField.INFO_ROW), row.text, row.target)
                }
            }
        }
    }

    private fun DisplayedRow.Pin.revealed(chats: Map<Ctx, List<Item>>): Boolean {
        if (drop.seq !in 1..frame.view.revealed) return false
        if (frame.view.raw.inventory.pins[drop.pin]?.grantedSeq != drop.seq) return false
        val items = if (context is OpContext.InThread) chats[context] ?: return false else frame.view.items(context)
        return items.getOrNull(items.binarySearchBy(drop.seq) { it.seq }) === drop
    }
}

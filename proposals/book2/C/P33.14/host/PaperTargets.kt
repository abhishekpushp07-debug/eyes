package studio.surfaces.answer

import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.script.model.ir.Document
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as NoAnswer
import studio.script.model.ir.Target

/** Keep this slot with the directory. Every publication is distinct, including a return to the same data. */
internal class PaperEntry(val file: AssetId, document: Document) {
    inner class Edition(val document: Document) : PaperAnswer.Publication {
        override val current get() = edition === this
    }

    var edition: Edition? = Edition(document)
        private set

    fun publish(document: Document?) {
        edition = document?.let { Edition(it) }
    }
}

internal fun PaperEntry.openPaper(
    options: Collection<Target>, closeQuestion: String,
    miss: (Target) -> Unit, submit: (Target) -> Boolean
): PaperAnswer<Target>? {
    val version = edition ?: return null
    return PaperAnswer.published(version, options, NoAnswer, closeQuestion, {
        when (it) {
            is Target.Line -> it.file.value
            is LogRowTarget -> it.file.value
            else -> null
        }
    }, miss, submit)?.takeIf { it.document == file.value }
}

/** Resolve the expected document from the directory entry, independently of the displayed transcript. */
internal fun PaperAnswer<Target>.Page.answerScan(
    entry: PaperEntry, shown: ScanLines, image: String?, development: Boolean
): ScanPage = ScanPage(shown, image, development, object : LineActions {
    init {
        val source = entry.edition
        if (source != null && source.document === shown.fallback) attachScan(source, this)
    }

    override fun available(target: LineTarget): Set<LineAction> =
        if (acceptsScan(this) && shown.lookup(target) != null)
            setOf(LineAction.ANSWER) else emptySet()

    override fun dispatch(target: LineTarget, action: LineAction) =
        action in available(target) && tap(Target.Line(entry.file, target.line))
})

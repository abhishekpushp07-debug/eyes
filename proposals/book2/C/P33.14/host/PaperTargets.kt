package studio.surfaces.answer

import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.script.model.ir.Document
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as NoAnswer
import studio.script.model.ir.Target

internal fun openPaper(
    options: Collection<Target>, closeQuestion: String,
    miss: (Target) -> Unit, submit: (Target) -> Boolean
) = PaperAnswer.open(options, NoAnswer, closeQuestion, {
    when (it) {
        is Target.Line -> it.file.value
        is LogRowTarget -> it.file.value
        else -> null
    }
}, miss, submit)

/** Resolve the expected document from the directory entry, independently of the displayed transcript. */
internal fun PaperAnswer<Target>.Page.answerScan(
    file: AssetId, expected: Document, shown: ScanLines, image: String?, development: Boolean
): ScanPage = ScanPage(shown, image, development, object : LineActions {
    override fun available(target: LineTarget): Set<LineAction> =
        if (acceptingDocument == file.value && shown.fallback === expected && shown.lookup(target) != null)
            setOf(LineAction.ANSWER) else emptySet()

    override fun dispatch(target: LineTarget, action: LineAction) =
        action in available(target) && tap(Target.Line(file, target.line))
})

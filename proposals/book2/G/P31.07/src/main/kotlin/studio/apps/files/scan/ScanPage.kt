package studio.apps.files.scan

import studio.apps.files.doc.Sheet
import studio.apps.files.doc.TemplateLayout

internal enum class LineAction { SELECT, SAVE, MARK_WORDS, ANSWER }

/** The viewer owns one live typed-line dispatcher. Dispatch must recheck eligibility and question lifetime. */
internal interface LineActions {
    fun available(target: LineTarget): Set<LineAction>
    fun dispatch(target: LineTarget, action: LineAction): Boolean
}

/** One page of a bound scan. Hit coordinates are in image space after the viewer inverts pan and zoom. */
internal class ScanPage(
    val transcript: ScanLines,
    decodedImage: String?,
    development: Boolean,
    private val actions: LineActions,
) {
    val image = decodedImage?.takeIf { it.isNotBlank() && transcript.mapped }
    val showPictureOwed = development && image == null
    private var selection: ScanLine? = null
    private var searchHit: ScanLine? = null
    val selected: LineTarget? get() = selection?.target
    val outline: Region? get() = if (image == null) null else (selection ?: searchHit)?.region

    fun fallback(layout: TemplateLayout, width: Int, scale: Float): Sheet? =
        if (image != null) null else layout.measure(transcript.fallback, width, scale).sheets[transcript.page - 1]

    fun openSearchHit(target: LineTarget): Boolean {
        searchHit = transcript.lookup(target) ?: return false
        selection = null
        return true
    }

    fun clear() {
        selection = null
        searchHit = null
    }

    fun select(target: LineTarget): Boolean {
        selection = transcript.lookup(target) ?: return false
        searchHit = null
        return true
    }

    fun longPress(x: Double, y: Double): Boolean {
        if (image == null) return false
        return select(transcript.hit(x, y)?.target ?: return false)
    }

    fun available(): Set<LineAction> = selected?.let(actions::available).orEmpty()

    fun perform(action: LineAction): Boolean {
        val target = selected ?: return false
        return action in actions.available(target) && target == selected && actions.dispatch(target, action)
    }

    fun tap(x: Double, y: Double): Boolean {
        if (!longPress(x, y)) return false
        perform(LineAction.ANSWER)
        return true
    }
}

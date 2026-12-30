package studio.ui.settings.panel

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.Away
import studio.panel.LostWhy
import studio.panel.MissKind
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.script.model.seal.BuildMark

/** His page before anything happened, and after one evening. */
@Suppress("MagicNumber") // A sample day.
internal object SamplePage {
    private val day = PanelDay(20_000)
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)
    private val end = at.copy(line = 90)
    val empty =
        PanelFile(BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() }), PanelYes(promise = WORDING))
    val full =
        empty.copy(
            yes = PanelYes(WORDING, WORDING),
            records =
                listOf(
                    PanelRecord.Stop(at, day, Away.DAY),
                    PanelRecord.Miss(at.copy(line = 52), day, MissKind.OPTION, nth = 1, option = 2),
                    PanelRecord.Solved(at.copy(line = 52), day, hint = 2),
                    PanelRecord.Lost(at.copy(line = 61), day, LostWhy.WHO),
                    PanelRecord.Finished(end, day),
                    PanelRecord.Answer(end, day, AfterQuestion.HARDEST, AfterAnswer.PACE),
                ),
            words = listOf(PanelWords(end, day, "The letter under the stairs.")),
        )
}

internal object NoActions : PageActions {
    override fun agree(yes: PanelYes) = Unit

    override fun say(words: PanelWords) = Unit

    override fun erase() = Unit

    override fun save(text: String) = Unit

    override fun leave(done: (Boolean) -> Unit) = done(true)
}

/** Every stop of a screen reader on a phone of 360 dp, from top to bottom, after some frames have passed. */
@Suppress("MagicNumber") // The upper left corner.
internal fun ComposeView.nodes(
    height: Int = PHONE_HEIGHT,
    pass: () -> Unit,
): List<SemanticsNode> {
    pass()
    measure(
        MeasureSpec.makeMeasureSpec(PHONE_WIDTH, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
    )
    layout(0, 0, PHONE_WIDTH, height)
    val found = mutableListOf<SemanticsNode>()

    fun collect(node: SemanticsNode) {
        found += node
        node.children.forEach(::collect)
    }
    collect((getChildAt(0) as RootForTest).semanticsOwner.rootSemanticsNode)
    return found
}

internal val SemanticsNode.isButton: Boolean get() = SemanticsActions.OnClick in config

/** What stands in this stop, without what a description says instead. */
internal fun SemanticsNode.texts(): List<String> = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

private const val PHONE_WIDTH = 360
private const val PHONE_HEIGHT = 640

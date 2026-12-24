package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack

internal fun SlicePlayer.commitDay(
    pack: EpisodePack,
    action: Input.Fill,
) {
    val page = pack.pages[action.page]
    action.values.forEachIndexed { index, value ->
        val gaps =
            nodes().filter { node ->
                node.action() != null && node.config.contains(SemanticsProperties.Selected) &&
                    node.config.contains(SemanticsProperties.ContentDescription)
            }
        check(gaps.size == action.values.size) { "Missing blanks at $index" }
        if (index == gaps.size / HALF) mark("half")
        press("blank", gaps[index])
        select("word", page.bank[value])
        settle()
    }
    val sign = findRow { it.config.contains(SemanticsActions.OnLongClick) }
    mark("day")
    check(sign.config[SemanticsActions.OnLongClick].action?.invoke() == true)
}

private const val HALF = 2

package studio.apps.files.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import studio.engine.query.Timelines
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

/** What he can do with a row he has touched, besides handing it in: keep it for his line, or let it go again. */
@Immutable
internal class RowKeep(
    val holds: (LogRowTarget) -> Boolean,
    val fits: (LogRowTarget) -> Boolean,
    val set: (LogRowTarget, Boolean) -> Unit,
)

internal val LocalRowKeep = compositionLocalOf<RowKeep?> { null }

/** A row has no other use than the line, so where the title keeps no timeline there is nothing to keep it for. */
@Composable
internal fun keepsRows(
    pack: EpisodePack,
    register: @Composable () -> Unit,
) {
    if (Timelines.of(pack) != null) return register()
    CompositionLocalProvider(LocalRowKeep provides null, register)
}

@Composable
internal fun keepButton(row: Target) {
    val keep = LocalRowKeep.current ?: return
    if (row !is LogRowTarget) return
    val held = keep.holds(row)
    if (!held && !keep.fits(row)) return
    QuietButton(Studio.lexicon.text(if (held) P67Words.LET_GO else P67Words.KEEP), { keep.set(row, !held) })
}

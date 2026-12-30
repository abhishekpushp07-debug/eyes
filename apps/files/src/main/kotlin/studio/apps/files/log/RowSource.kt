package studio.apps.files.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import studio.apps.files.calls.CallSource
import studio.apps.files.calls.callPage
import studio.apps.files.list.FileHit
import studio.apps.files.matches
import studio.engine.session.TitleSession
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.ui.phone.plugin.LocalArgumentLinks

/** A register or a call record, open at one row, and the row is marked. It is only read here. */
public fun rowSource(
    owner: TitleSession,
    cast: Cast,
    pack: EpisodePack,
): @Composable (LogRowTarget) -> Unit {
    val playback = owner.state.value.playback
    return read@{ row ->
        val frame = owner.state.collectAsState().value
        if (frame.playback != playback || !pack.matches(frame)) return@read
        val file = remember(frame, row) { owner.revealedFiles(frame)?.files?.singleOrNull { it.id == row.file } }
        val log = file?.source as? FileContent.Log ?: return@read
        CompositionLocalProvider(LocalArgumentLinks provides null) {
            callPage(owner, cast, CallSource(file.id, LogTable.record(pack, log), row.number, isSource = true), null) {
                register(FileHit(file, row.number), pack, log, LogAnswers())
            }
        }
    }
}

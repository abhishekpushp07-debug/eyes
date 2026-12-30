package studio.ui.phone.lock

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.casefile.caseFile
import studio.engine.casefile.previously
import studio.engine.query.CaseFile.Scene
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.TitlePictures

/** What he is reminded of when he comes back, and the pictures of those days. Without it the lock is only a lock. */
@Stable
internal class Road(
    val moments: suspend () -> PersistentList<Scene>,
    val picture: @Composable (AssetId) -> Unit,
)

internal val LocalRoad: ProvidableCompositionLocal<Road?> = staticCompositionLocalOf { null }

internal fun TitleSession.road(
    title: TitlePack,
    images: PhotoSlot?,
): Road {
    val pictures = TitlePictures(title, images)
    return Road(::moments) { pictures.Behind(it) }
}

/** Nothing under a day. The engine says how much, and never what he has not reached. */
private suspend fun TitleSession.moments(): PersistentList<Scene> {
    val frame = state.value
    val recap = frame.director.recap ?: frame.restoredRecap ?: return persistentListOf()
    return caseFile(frame).previously(recap.awayMs)
}

@Composable
private fun TitlePictures.Behind(id: AssetId) {
    val asset = asset(id) ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Picture(asset, DpSize(maxWidth, maxHeight), Modifier.fillMaxSize())
    }
}

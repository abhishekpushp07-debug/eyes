package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.withContext
import studio.engine.phone.Phones
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.phone.notify.DirectedNotices
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides

/**
 * Each phone of a title brings its own walls, sounds and touches. A wall is read while the screen is still dark, and [own],
 * the wall of the title, is not read twice. The small tables of sounds are all read at the start: a phone clicks at once.
 */
@Composable
internal fun rememberPhoneSets(
    graph: AppGraph,
    title: TitlePack,
    cues: TitleCues,
    own: () -> LockWallpaper?,
): @Composable (PhoneProfile) -> PhoneSet {
    val shells by
        produceState(emptyMap<PhoneProfile, ShellCueOverrides>(), graph, title) {
            val looks = Phones.all(title).mapNotNull { it.profile }
            if (looks.isEmpty()) return@produceState
            value = withContext(graph.dispatchers.io) { looks.associateWith { graph.packs.shellOverrides(title, it) } }
        }
    return remember(graph, title, cues) {
        { look ->
            val shared = look.walls() == title.manifest.phone.walls()
            val wall = if (shared) own() else rememberWallpaper(graph, title, look, Studio.reduceMotion).value
            val shell = shells[look] ?: cues.shell
            val motion = rememberLockMotion(wall)
            val notices = remember(shell) { DirectedNotices(title, shell) }
            SideEffect { cues.notices = notices }
            remember(wall, shell, motion) { PhoneSet({ wall?.home }, shell, { wall?.image }, motion) }
        }
    }
}

private fun PhoneProfile.walls() = listOf(wallpaper, lockWallpaper)

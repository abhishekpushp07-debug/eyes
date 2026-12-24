package studio.ui.hub

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Overlay
import studio.ui.testkit.Shot
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TitleShotsTest {
    @Test
    fun listAndDestructiveConfirmations() {
        val current = sampleTitle(progress = ongoing)
        val fresh = sampleTitle()
        val done = sampleTitle(progress = HubProgress(finishedEpisodes = EPISODES))
        assertEquals(FIRST, fresh.reached)
        assertEquals(ongoing.currentEpisode, current.reached)
        assertEquals(EPISODES, done.reached)
        capture("new", fresh)
        capture("current", current)
        capture("done", done)
        capture("restart", current, restartDialog(current, {}, {}))
        capture("reset", current, resetDialog(current, {}, {}))
    }

    @Test
    fun cancellationNeverCallsTheDestructiveAction() {
        var changes = ZERO
        val dialog = resetDialog(sampleTitle(), {}) { changes++ }
        checkNotNull(dialog.secondary).onClick()
        assertEquals(ZERO, changes)
        dialog.confirm.onClick()
        assertEquals(FIRST, changes)
    }

    private fun capture(
        name: String,
        title: HubTitle,
        dialog: Overlay? = null,
    ) {
        Shot.matrix("title-$name", themes = listOf(true), scales = listOf(NORMAL)) {
            TitlePage(title, {}, {}, {}, dialog, {})
        }
    }
}

private const val NORMAL = 1f
private const val FIRST = 1
private const val ZERO = 0

package studio.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.render.fx.watch.FrameTag
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneFrameTag.Screen
import studio.ui.phone.shell.PhoneFrameTag.Surface

internal class WindowFrameTagsTest {
    @Test
    fun mountedPagesOverrideLostFocusAndClearOnDisposal() =
        runTest {
            val pages = WindowFrameTags()
            val story = MutableStateFlow(FrameTag("home", null))
            val seen = mutableListOf<FrameTag>()
            val collector = launch { pages.observe(story).toList(seen) }
            testScheduler.advanceUntilIdle()
            pages.publish(PhoneFrameTag(Screen.FILES, Surface.DIALOG))
            testScheduler.advanceUntilIdle()
            story.value = FrameTag("app", null)
            testScheduler.advanceUntilIdle()
            pages.publish(PhoneFrameTag(Screen.FILES, Surface.SHADE))
            testScheduler.advanceUntilIdle()
            story.value = FrameTag("home", "gate")
            testScheduler.advanceUntilIdle()
            pages.publish(null)
            testScheduler.advanceUntilIdle()
            collector.cancel()
            assertEquals(
                listOf(
                    FrameTag("home", null),
                    FrameTag("files", "dialog"),
                    FrameTag("files", "shade"),
                    FrameTag("files", "gate"),
                    FrameTag("home", "gate"),
                ),
                seen,
            )
        }
}

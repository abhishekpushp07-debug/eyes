package studio.app.book3

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.shows
import studio.script.model.words.P57Words
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A cheap phone that is busy with something else: his finger is long done, and the disk has not answered yet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SlowDiskApp::class, qualifiers = "w360dp-h720dp-mdpi")
internal class PanelSlowDiskTest : PanelScreens() {
    @Test
    fun nothingIsCalledNotedBeforeTheDiskHasAnswered() =
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            seesTheRing(activity)
            elapse(READS_MS)
            val disk = (app as SlowDiskApp).disk
            disk.busy = true
            touchesTheRing(activity)
            elapse(BUSY_MS)
            assertEquals(inTitle.text(P57Words.LOST_READY), saysTheRing(activity))
            assertFalse(activity.shows(inTitle.text(P57Words.LOST_ASK)), "the card says it as well")
            assertFalse(activity.shows(inTitle.text(P57Words.LOST_FULL)), "and nobody knows yet that it is full")
            disk.free()
            await { activity.shows(inTitle.text(P57Words.LOST_ASK)) }
            assertEquals(inTitle.text(P57Words.LOST_NOTED), saysTheRing(activity))
        }

    private companion object {
        const val READS_MS = 10_000L
        const val BUSY_MS = 500L
    }
}

internal class SlowDiskApp : SealedApp() {
    val disk by lazy { SlowDisk(tasks.dispatchers.io[ContinuationInterceptor] as CoroutineDispatcher) }

    override fun ofPanel() = tasks.dispatchers.copy(io = disk)
}

/** While it is [busy] whatever it is given waits, in the order in which it came. */
internal class SlowDisk(
    private val disk: CoroutineDispatcher,
) : CoroutineDispatcher() {
    private val waiting = ArrayDeque<Pair<CoroutineContext, Runnable>>()
    var busy = false

    fun free() {
        busy = false
        while (waiting.isNotEmpty()) waiting.removeFirst().let { (context, block) -> disk.dispatch(context, block) }
    }

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        if (busy) waiting.addLast(context to block) else disk.dispatch(context, block)
    }
}

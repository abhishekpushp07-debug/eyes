package studio.apps.chat

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ScrollingDateShotsTest {
    private val source = MediaSessionFixture()
    private val lines =
        listOf(
            "I've finished the first set of prints.",
            "The light in the courtyard turned out better than I expected.",
            "Can you collect them in the morning?",
            "I'll leave two boxes under the long table.",
            "The small box has the test prints.",
            "The blue one has the photographs for the exhibition.",
            "Keep them flat if you can.",
            "There's a folder for the gallery on the desk as well.",
            "I almost forgot the labels.",
            "I've put those in a separate envelope.",
            "The dates on the backs are correct.",
            "Please use the smaller frames for the portraits.",
            "And hang the river pictures together.",
            "They make more sense as a pair.",
            "The driver will be outside just after eight.",
            "He knows which entrance to use.",
            "My spare key is inside the little drawer by the front window.",
            "Leave it with the gallery when you're done.",
            "I'll meet you there after lunch.",
        )

    private fun passage(): EpisodePack {
        val actor =
            source.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val first = StoryInstant(source.pack.header.date, StoryClock(START_MINUTE))
        val script =
            buildList {
                add(Op.Enter(source.context))
                lines.forEachIndexed { i, line -> add(Op.Say(actor, Body.Text(line), first + i.toLong())) }
                add(Op.Say(player, Body.Text("I'll be there at eight.")))
                add(Op.Lock("End", true))
            }
        return EpisodePack(source.pack.header, script).withAssets(false, emptyList()).withHashes()
    }

    @Test
    fun aHeldDragShowsTheTopDayAboveTheNewDaySeparator() {
        val pack = passage()
        source.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(ZERO)
            val notice =
                session.state.value.director.notices
                    .last()
            session.intent(Intent.Unlock(notice))
            session.intent(Intent.Focus(source.context))
            time.advanceUntilIdle()
            val items =
                session.state.value.view
                    .items(source.context)
            assertEquals(lines.size, items.size)
            val graph = InstalledChat(session, source.title, pack)
            val route =
                AppRoute(
                    source.cast.threads
                        .single()
                        .host,
                    source.thread,
                )
            val plugin = ChatPlugins.forTitle(source.title).single { it.kind == "chat" }
            val config = ShotConfig.PhoneTall
            val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
            lateinit var frame: Bitmap
            graph.host.use { host ->
                withConversation(viewport, {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    view.settleChat(FRAMES)
                    view.layoutChat()
                    frame = view.dragThroughMidnight()
                }
            }
            frame.captureInstalled("timeline-date", config)
        }
    }

    private fun ComposeView.dragThroughMidnight(): Bitmap {
        val down = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            y: Float,
        ) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, width / HALF, y, NO_MODIFIERS)
            try {
                val consumed = dispatchTouchEvent(event)
                assertTrue(consumed || action == MotionEvent.ACTION_CANCEL)
            } finally {
                event.recycle()
            }
            settleChat()
        }
        send(MotionEvent.ACTION_DOWN, START_Y)
        send(MotionEvent.ACTION_MOVE, START_Y - SLOP)
        // The inline date is partly clipped here. A floating copy would cover it.
        assertDays(timelineNode().boundsInRoot.top)
        send(MotionEvent.ACTION_MOVE, END_Y)
        layoutChat()
        // The first row has left the list. Only the floating label can supply its date.
        assertDays()
        return captureChat().also { send(MotionEvent.ACTION_CANCEL, END_Y) }
    }

    private fun ComposeView.assertDays(clippedAt: Float? = null) {
        val dates =
            chatNodes()
                .filter { it.layoutInfo.isPlaced }
                .mapNotNull { node ->
                    val label =
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            ?.singleOrNull()
                            ?.text
                    if (label == "Yesterday" || label == "Today") label to node.boundsInRoot.top else null
                }.sortedBy { it.second }
        assertEquals(listOf("Yesterday", "Today"), dates.map { it.first })
        if (clippedAt != null) assertEquals(clippedAt, dates.first().second)
        assertTrue(dates.zipWithNext().all { (a, b) -> a.second < b.second })
    }

    private companion object {
        const val START_MINUTE = 1432
        const val ZERO = 0L
        const val NO_MODIFIERS = 0
        const val FRAMES = 24
        const val HALF = 2f
        const val SLOP = 32f
        const val START_Y = 610f
        const val END_Y = 480f
    }
}

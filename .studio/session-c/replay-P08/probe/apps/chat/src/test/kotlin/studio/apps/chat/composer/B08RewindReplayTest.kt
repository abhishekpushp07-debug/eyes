package studio.apps.chat.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.chatNodes
import studio.apps.chat.layoutChat
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.selectMessage
import studio.apps.chat.withConversation
import studio.engine.FirstRight
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.vm.Emit
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import kotlin.test.Test

// Only the first delivered incoming text after an accepted input is exercised. No private text is logged.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class B08RewindReplayTest {
    private class Rewind(
        val thread: ThreadId,
        val bubble: Item.Bubble,
        val earlier: World,
        val later: World,
    )

    private fun findRewind(): Rewind {
        val driver = EngineDriver.forTitle(referenceId)
        driver.start(1)
        val (title, pack) = driver.fixture
        var journal = Journal()
        while (true) {
            val decision = checkNotNull(FirstRight(driver.fixture, driver.step))
            val step = driver.apply(decision)
            for (event in step.emits.filterIsInstance<Emit.ItemAdded>()) {
                val contact = (event.context as? OpContext.InThread)?.id ?: continue
                val item = event.item as? Item.Bubble ?: continue
                if (item.from == step.world.player || item.body !is Body.Text) continue
                val prior = Replayer.replay(pack, World.start(title, pack), journal)
                check(prior is ReplayResult.Finished)
                return Rewind(contact, item, prior.step.world, step.world)
            }
            journal = journal.append(decision)
        }
    }

    @Test
    fun rewindRetiresHeldNodeAndDropsQueuedSpeechEvenWhenClockAdvances() {
        val replay = findRewind()
        val active = mutableStateOf(replay.later)
        val selected = Selection({})
        val seq = replay.bubble.seq.toLong()
        val queue = IncomingAnnouncements(Lexicons.defaults, { error("Rewound speech escaped") })
        val eligible = { active.value.threads[replay.thread]?.items?.contains(replay.bubble) == true }
        val body = (replay.bubble.body as Body.Text).text
        queue.add(0, true, "Speaker", body, eligible)
        queue.advance(999, true)
        withConversation(content = {
            if (eligible()) {
                val target = Modifier.size(48.dp).selectMessage(seq, selected, "Select")
                Box(target.replyAction("Reply") { error("Rewound reply escaped") })
            }
        }) { view ->
            val row = view.chatNodes().single { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
            val held = checkNotNull(row.config[SemanticsActions.OnLongClick].action)
            val reply = row.config[SemanticsActions.CustomActions].single()
            check(held() && selected.key == seq)
            active.value = replay.earlier
            check(!eligible())
            selected.windowChanged { eligible() }
            view.layoutChat()
            queue.advance(1000, true)
            check(!held() && !reply.action() && selected.key == null)
        }
    }
}

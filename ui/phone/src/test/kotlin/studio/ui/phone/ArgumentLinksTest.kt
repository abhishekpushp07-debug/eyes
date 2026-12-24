package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.ArgumentLinks
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArgumentLinksTest {
    private val incoming = listOf(Op.Enter(chat), Op.Say(sender, Body.Text(TEXT)))
    private val program = NoticeProgram(incoming, follow = false)
    private val chosen = mutableListOf<Target>()
    private var pinned = false

    private fun active(): VirtualDirector<TitleSession, SessionState> {
        val answer = OptionDef("Show", targets = listOf(Target.Thread(chat.id)))
        val cross = InteractionDef(Presentation.TOOL, "cross", Resolution.RETRY, "Find", null, listOf(answer))
        val fields = mapOf("choice.${incoming.size}" to JsonObject(emptyMap()))
        val episode = EpisodePack(program.episode.header, program.episode.ops, listOf(cross), direction = fields)
        return VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, program.title, episode, clock, dispatcher = worker)
            },
            { it.state },
        ).also { time ->
            time.advance(START)
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            owner.intent(Intent.Unlock(owner.state.value.director.notices.single()))
            time.advanceUntilIdle()
        }
    }

    @Test
    fun onlyTheWaitingSlotCanReceiveARevealedRowAndNothingIsSubmitted() {
        active().use { time ->
            val owner = time.director
            val original = owner.state.value
            val seq = original.view.items(chat).single().seq
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            check(links.message(chat.id, seq) == null)
            val binding = checkNotNull(links.find(original, chosen::add))
            check(pinned && links.offer(Target.Thread(group.id)) == null)
            check(links.message(chat.id, seq.inc()) == null)
            val select = checkNotNull(links.message(chat.id, seq))
            owner.intent(Intent.Focus(null))
            time.advanceUntilIdle()
            check(select() && !pinned && !select())
            check(chosen.single() == Target.Message(chat.id, TEXT))
            binding.close()
            time.advanceUntilIdle()
            check(owner.state.value.committedInputs == original.committedInputs)
        }
    }

    @Test
    fun backReplacementAndDisposalRetireTheWholeConversationAction() {
        active().use { time ->
            val owner = time.director
            val frame = owner.state.value
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            val target = Target.Thread(chat.id)
            val first = checkNotNull(links.find(frame, chosen::add))
            val stale = checkNotNull(links.offer(target))
            check(links.resume() && !pinned && !stale())
            val replacement = checkNotNull(links.find(frame, chosen::add))
            first.close()
            check(!stale() && checkNotNull(links.offer(target))())
            check(chosen.single() == target)
            replacement.close()
            val pending = checkNotNull(links.find(frame, chosen::add))
            val last = checkNotNull(links.offer(target))
            pending.close()
            check(!last() && links.offer(target) == null && !links.resume())
            time.advanceUntilIdle()
            check(owner.state.value.committedInputs == frame.committedInputs)
        }
    }

    private companion object {
        const val START = 0L
        const val TEXT = "At the station"
    }
}

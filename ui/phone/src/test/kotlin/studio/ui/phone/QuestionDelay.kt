package studio.ui.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.ToolChoices
import studio.ui.phone.shell.observeDelays
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal fun delayedQuestion(
    episode: EpisodePack,
    thread: ThreadId,
): EpisodePack {
    val target = Target.Message(thread, "Incoming")
    val answer = OptionDef("Shown", targets = listOf(target))
    val question = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(answer))
    val pc = episode.ops.indexOfFirst { it is Op.Ask }
    val fields = JsonObject(mapOf("optionDelayMs" to JsonPrimitive(WAIT_MS)))
    return EpisodePack(episode.header, episode.ops, listOf(question), direction = mapOf("choice.$pc" to fields))
}

internal fun checkDelayBoundary(
    time: VirtualDirector<TitleSession, SessionState>,
    actions: ToolChoices,
) {
    val original = time.director.state.value
    val states = MutableStateFlow(original)
    val calls = mutableListOf<SessionState>()
    val observer =
        object : ToolChoices by actions {
            override fun elapsed(
                frame: SessionState,
                elapsedMs: Long,
            ) {
                assertEquals(WAIT_MS, elapsedMs)
                calls.add(frame)
            }
        }
    val job = time.scope.launch { observer.observeDelays(states) }
    try {
        time.advance(WAIT_MS.dec())
        assertTrue(calls.isEmpty())
        states.value =
            original.copy(director = original.director.copy(focus = OpContext.InThread(NoticePlayback.chat.id)))
        time.advance(TICK_MS)
        assertSame(states.value, calls.single())
        states.value = original.copy(playback = original.playback.inc())
        time.advance(WAIT_MS.dec())
        states.value = original.copy(director = original.director.copy(locked = true))
        time.advance(WAIT_MS)
        assertEquals(FIRST, calls.size)
    } finally {
        job.cancel()
    }
}

private const val WAIT_MS = 300L
private const val TICK_MS = 1L
private const val FIRST = 1

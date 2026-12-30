package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.CallState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.vm.Input
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

/** A call lies over the lock screen, and what he chooses there counts. Without one a locked phone answers nothing. */
internal class LockedRingTest {
    @Test
    fun onALockedPhoneOnlyARingCanBeAnswered() {
        val roles = JsonObject(mapOf("call" to JsonArray(listOf("answer", "decline").map(::JsonPrimitive))))
        val choices = listOf(CallStory.option("Take it", "TAKEN"), CallStory.option("Not now", "LEFT"))
        for (rings in listOf(true, false)) {
            val ring = listOfNotNull(CallStory.inChat, CallStory.event("incoming").takeIf { rings }, Op.Ask(FIRST))
            session(CallStory(ring, choices, mapOf("choice.${ring.lastIndex}" to roles))).use { time ->
                time.advance(A_WHILE_MS)
                val frame = time.director.state.value
                assertEquals(true to rings, frame.director.locked to (frame.call is CallState.Ringing))
                var taken: Boolean? = null
                time.director.playFrom(frame, Input.Choose(FIRST, FIRST)) { accepted, _ -> taken = accepted }
                time.advance(NOW)
                assertEquals(rings, taken)
            }
        }
    }

    private fun session(story: CallStory) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, story.title, story.pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private companion object {
        const val FIRST = 0
        const val NOW = 0L
        const val A_WHILE_MS = 60_000L
    }
}

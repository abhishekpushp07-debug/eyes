package studio.app.book3

import android.media.AudioManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.director.DirectorMode
import studio.engine.session.CallState
import studio.engine.session.PackSource
import studio.engine.session.call
import studio.engine.world.EpisodeKey
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Somebody on the line asks for a tool. The whole app as it is, and the call is written into the small title of Phase 62. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = CalledPhone::class, qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class CallErrandWalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun heLooksWhileSheWaits() = walk("on-the-line", early = false)

    @Test
    fun withLargeWordsWhileSheStillSpeaks() {
        val before = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            walk("on-the-line-large", early = true)
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private fun walk(
        name: String,
        early: Boolean,
    ) = SlicePlayer(frames).use { player ->
        BenchWalk(player, name).asked(early)
    }

    /** [early]: he does not wait until she has finished her sentence. */
    private fun BenchWalk.asked(early: Boolean) {
        enter()
        assertFalse(player.hasTheVoice())
        var gone = false
        player.progress = {
            player.takesTheCall()
            if (early && !gone && player.state.interaction != null) goes(early).also { gone = true }
        }
        player.reachDecision()
        if (!gone) goes(early)
        // Its files come from a real worker, in real time.
        player.advanceUntil("the tool") { shows(ANSWER) }
        wait(A_MOMENT)
        see("he looks")
        looks()
        touch(ANSWER)
        wait(A_MOMENT)
        see("she answers")
        assertTrue(shows("On my porch, while I was out."))
        assertTrue(player.hasTheVoice())
        player.advanceUntil("she has hung up") { player.state.call == CallState.Idle }
    }

    private fun BenchWalk.goes(speaks: Boolean) {
        wait(AWAKE)
        see("asked on the line")
        val asked = player.root.readAloud()
        assertTrue(QUESTION in asked && TOOL in asked, "$asked")
        assertEquals(speaks, player.speaks())
        touch(TOOL)
        assertEquals(speaks, player.speaks(), "She finishes her sentence")
    }

    /** The tool lies in front of him, the call is small, and neither the story nor the voice of the phone has let go of it. */
    private fun BenchWalk.looks() {
        assertEquals(NOTHING, player.state.committedInputs)
        val aloud = player.root.readAloud()
        assertTrue(ANSWER in aloud && BACK in aloud, "$aloud")
        assertFalse(CalledPhone.ASKS in aloud, "$aloud")
        val since = player.line().elapsedMs
        assertTrue(player.hasTheVoice())
        wait(A_MOMENT)
        assertTrue(player.line().elapsedMs >= since)
        assertEquals(DirectorMode.IDLE, player.state.director.mode)
        assertTrue(player.hasTheVoice())
    }

    private fun SlicePlayer.line() = assertIs<CallState.Connected>(state.call)

    /** Her sentence stands there, and its time is not over. A story that waits for him to come back is in another mode. */
    private fun SlicePlayer.speaks() = state.director.mode == DirectorMode.REVEALING

    /** Nothing else in this title asks for the sound of the phone, so whoever has it is the call. */
    private fun SlicePlayer.hasTheVoice(): Boolean {
        val sound = shadowOf(activity.getSystemService(AudioManager::class.java))
        val asked = sound.lastAudioFocusRequest?.audioFocusRequest
        return asked != null && sound.lastAbandonedAudioFocusRequest !== asked
    }

    private fun SlicePlayer.takesTheCall() {
        if (state.call !is CallState.Ringing) return
        advanceUntil("her voice") {
            nodes().firstOrNull { "Answer" in it.labels() && it.action() != null }?.let { press("answer", it) }
            state.call is CallState.Connected
        }
    }

    private companion object {
        const val LARGE = 1.5f
        const val A_MOMENT = 1.6
        const val AWAKE = 0.5
        const val NOTHING = 0
        const val TOOL = "TAPE"
        const val QUESTION = "Who was not where they say they were?"
        const val ANSWER = "Jory, in the old mill"
        const val BACK = "Back to the call with Una"
    }
}

/** The phone of a title in which Una rings before she asks. */
internal class CalledPhone : WalkPhone() {
    override fun source(): PackSource = Called(super.source())

    private class Called(
        private val packs: PackSource,
    ) : PackSource by packs {
        override suspend fun title(id: TitleId) =
            packs.title(id).map { title ->
                if (id != small) return@map title
                val call = ThreadDef(line.id, "CALL · Una", ThreadKind.CALL, "Una", AppId("chat"), listOf(una))
                title.copy(cast = Cast(title.cast.contacts, title.cast.threads + call))
            }

        override suspend fun episode(key: EpisodeKey) =
            packs.episode(key).map {
                if (key.title ==
                    small
                ) {
                    it.rung()
                } else {
                    it
                }
            }

        /** All until the first question, then a call with the last one in it. */
        private fun EpisodePack.rung(): EpisodePack {
            val first = ops.indexOfFirst { it is Op.Ask }
            val call =
                listOf(
                    Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Una"))),
                    Op.Enter(line),
                    Op.Say(una, Body.Text(ASKS)),
                    Op.Ask(interactions.lastIndex),
                    Op.Sys(SysEvent("call.ended", mapOf("who" to "Una", "dur" to "0 min 20 sec"))),
                    Op.Enter(OpContext.InThread(ThreadId("una"))),
                    Op.Say(una, Body.Text(LATER)),
                )
            return EpisodePack(
                header,
                ops.take(first) + call + ops.last(),
                interactions,
                pages,
                pins,
                places,
                assets,
                direction.filterKeys { (it.substringAfterLast('.').toIntOrNull() ?: WHOLE) < first },
                infoPages,
                tables = tables,
            )
        }
    }

    companion object {
        const val ASKS = "Listen to all three again, one after the other, and take your time. I stay on the phone."
        const val LATER = "I will go and ask."

        /** What belongs to the episode and not to one of its lines. */
        private const val WHOLE = 0
        private val small = TitleId("p62")
        private val una = ContactId("una")
        private val line = OpContext.InThread(ThreadId("call-una"))
    }
}

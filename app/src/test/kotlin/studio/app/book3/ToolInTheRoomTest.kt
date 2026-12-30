package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.TestPacks
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** In the middle of a hearing the story asks with a tool that is not one of the room. He must find it, or the evening stands still. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StrangeToolApp::class, qualifiers = "w360dp-h568dp-xhdpi")
internal class ToolInTheRoomTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun heCanReachIt() =
        inTheHearing(frames) {
            until(ASKED)
            settle(STILL)
            photo("strange-tool")
            press("the tool", assertNotNull(offers(TOOL), "${state.director.mode} ${seen()}"))
            settle(STILL)
            photo("strange-tool-open")
            touch("Say nothing")
            assertNotEquals(ASKED, state.interaction?.prompt)
            assertTrue(TABLE in seen(), "He is back in the room: ${seen()}")
            photo("strange-tool-answered")
        }

    internal companion object {
        const val ASKED = "What do you ask her?"
        const val TOOL = "compare"
    }
}

internal class StrangeToolApp : FrameApp() {
    override fun source(): PackSource = Asking(TestPacks(listOf(TitleId("p70"))))

    private class Asking(
        private val packs: PackSource,
    ) : PackSource by packs {
        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = packs.episode(key).map(::asked)

        private fun asked(pack: EpisodePack): EpisodePack {
            val all =
                pack.interactions.map { one ->
                    if (ToolInTheRoomTest.ASKED !in one.prompt) return@map one
                    one.run {
                        InteractionDef(
                            Presentation.TOOL,
                            ToolInTheRoomTest.TOOL,
                            Resolution.COMMIT,
                            prompt,
                            anchor,
                            options,
                            closesAt,
                        )
                    }
                }
            return pack.run { EpisodePack(header, ops, all, pages, pins, places, assets, direction, infoPages, tables) }
        }
    }
}

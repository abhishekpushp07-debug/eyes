package studio.apps.social

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The story keeps a post and a story for him, as pins. They carry the mark of what he has, and he cannot give them back. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class GivenByTheStoryTest {
    private val pins = listOf("20:00" to HOME, "21:00" to NIGHT)

    private fun pinned(): EpisodePack {
        val pack =
            evening(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, HOME, 20),
                say(ben, NIGHT, 21),
                *Array(pins.size) { Op.Grant(PinId("PIN$it")) },
                say(ann, "Good night", 21, 10),
                Op.Lock("Night", true),
                social =
                    SocialTable(
                        post = listOf(Post("home", lineAt(1))),
                        story = listOf(Story("night", lineAt(2), minutes = 600)),
                    ),
            )
        val sources =
            pins.withIndex().associate { (at, pin) ->
                val source = JsonPrimitive("""message($pond, ${pin.first}, "${pin.second}")""")
                "pin.${at + 3}" to JsonObject(mapOf("source" to source))
            }
        return EpisodePack(
            pack.header,
            pack.ops,
            pins = pins.indices.map { PinDef(PinId("PIN$it"), "A pin", "") },
            direction = pack.direction + sources,
            tables = pack.tables,
        )
    }

    @Test
    fun itIsMarkedAsHisAndThereIsNothingToLetGo() =
        played(pinned()) {
            turnTo(OpContext.InApp(square))
            for (opens in listOf(HOME, "Story by Ben")) {
                touch(opens)
                assertTrue(!sees("Square") && sees("Kept"), "$opens: ${screen.said()}")
                assertEquals(emptyList(), screen.said().filter { it == "Keep" || it == "Let go" }, opens)
                touch("Back")
            }
            touch(HOME)
            touch("Open the page of Ann")
            lookDownTo("What you kept")
            assertTrue(sees("What you kept"), "${screen.said()}")
        }

    private companion object {
        const val HOME = "Home by nine"
        const val NIGHT = "Never sleeping again"
    }
}

package studio.script.compiler.check

import studio.script.compiler.bind.story.checkedTitle
import studio.script.compiler.bind.story.errors
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals

/** The practice title of three actions: the first names nothing, the second a conversation, the third only typed words. */
@Suppress("MagicNumber") // Lines of the binding file.
internal class ActionCheckTest {
    @Test
    fun anActionNamesAThingThatAFingerCanTouch() {
        val season = checkedTitle(Fixtures.repoRoot().resolve("titles/_fixtures/bad-action/broken"))
        val text =
            "Nobody can answer this action, because no option names a thing to touch. " +
                "Add targets = ['thread(...)'] to one"
        assertEquals(
            listOf(2, 15).map { "e1.bind.toml:$it $text" },
            season.errors.map { "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line} ${it.message}" },
        )
    }
}

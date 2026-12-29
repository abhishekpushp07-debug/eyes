package studio.app.book3

import android.app.Application
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.PhonePlayback
import studio.app.asSavedOnThisPhone
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One and the same person is called differently on two phones, and the title follows the phone in hand (P52.19). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class PhoneInHandTest {
    private val frames = ViewFrames()
    private val folder = Fixtures.repoRoot().resolve("build/titles/three").toFile()
    private val id = assertNotNull(TitleId.of("three").getOrNull())
    private val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())

    @Test
    fun everybodyStandsUnderTheNameThatThisPhoneHasSaved() {
        val expected = PackExpectation(id, SeasonId("s1"), FIRST, title.cast)
        val pack = assertNotNull(PackReader.read(folder.resolve("s1/e01.pack").readBytes(), expected).getOrNull())
        val story =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        story.use { time ->
            val owner = time.director
            val playback = PhonePlayback(owner, title)
            val seen = mutableListOf<String>()
            frames.mount { view ->
                view.setContent { seen += playback.asSavedOnThisPhone().title.nameOfKit() }
                repeat(TURNS) {
                    owner.intent(Intent.Unlock())
                    time.advanceUntilIdle()
                    val asked = owner.state.value.interaction
                    if (asked != null) owner.intent(Intent.Play(Input.Choose(asked.index, 0)))
                    time.advanceUntilIdle()
                    frames.advance(FRAME)
                }
            }
            assertEquals(listOf("Kit from the shop", "Kit"), seen.distinct())
        }
    }

    private fun TitlePack.nameOfKit() = cast.contacts.single { it.id.value == "kit" }.name

    private companion object {
        const val FIRST = 1
        const val TURNS = 4
        const val FRAME = 32L
    }
}

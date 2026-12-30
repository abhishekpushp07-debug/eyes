package studio.app.book3

import android.app.Application
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.PhonePlayback
import studio.app.asSavedOnThisPhone
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** One and the same person is called differently on two phones, and the title follows the phone in hand (P52.19). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
@Suppress("MagicNumber") // Two hands and the names on two phones are counted.
internal class PhoneInHandTest {
    private val frames = ViewFrames()
    private val folder = Fixtures.repoRoot().resolve("build/titles/three").toFile()
    private val id = assertNotNull(TitleId.of("three").getOrNull())
    private val title = assertNotNull(PackReader.readTitle(folder.resolve("title.pack").readBytes(), id).getOrNull())

    @Test
    fun everybodyStandsUnderTheNameThatThisPhoneHasSaved() =
        assertEquals(listOf("Kit from the shop", "Kit"), shown(title).map { it.title.nameOfKit() }.distinct())

    /** A new playback is a phone built anew, and nobody sees the old one laid down. */
    @Test
    fun aPhoneThatCallsEverybodyTheSameIsNotBuiltAnew() {
        val phones = checkNotNull(PhonesTable.TABLE.of(title))
        val same = PhonesTable(phones.devices.map { it.copy(names = emptyMap()) })
        val playbacks =
            shown(
                title.copy(
                    tables =
                        title.tables + (PhonesTable.TABLE.name to PhonesTable.TABLE.encode(same)),
                ),
            )
        assertEquals(1, playbacks.distinct().size)
    }

    /** Everything that stood on the screen while the first evening went through more than one hand. */
    private fun shown(title: TitlePack): List<PhonePlayback> {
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
            val seen = mutableListOf<PhonePlayback>()
            val hands = mutableSetOf<PhoneId?>()
            frames.mount { view ->
                view.setContent { seen += playback.asSavedOnThisPhone() }
                repeat(TURNS) {
                    owner.next()
                    time.advanceUntilIdle()
                    frames.advance(FRAME)
                    hands += Phones.inHand(owner.state.value)?.phone
                }
            }
            assertTrue(hands.size > 1, "$hands")
            return seen
        }
    }

    /** What somebody does who only wants to go on: unlock, go where the story is, take the first reply. */
    private fun TitleSession.next() {
        val now = state.value.director
        val notice = now.notices.lastOrNull()
        val asked = state.value.interaction
        val move =
            when {
                now.locked -> Intent.Unlock(notice)
                now.mode == DirectorMode.WAITING_FOCUS -> Intent.Focus(checkNotNull(notice).context)
                asked != null -> Intent.Play(Input.Choose(asked.index, YES))
                else -> Intent.Play(Input.Send)
            }
        intent(move)
    }

    private fun TitlePack.nameOfKit() = cast.contacts.single { it.id.value == "kit" }.name

    private companion object {
        const val FIRST = 1
        const val YES = 0
        const val TURNS = 12
        const val FRAME = 32L
    }
}

package studio.app

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.media.audio.PackAudio
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.VoiceTarget
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

/** The voice note of the mini title, sent alone and twice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places in a note of one second and the numbers of its lines.
internal class VoiceStartTest {
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$ROOT/title.pack")).getOrNull())
    private val source = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$ROOT/s1/e02.pack")).getOrNull())
    private val clip = source.header.assetRefs.single { it.kind == "voice" }
    private val context = OpContext.InThread(ThreadId("nell"))
    private val note = source.ops[checkNotNull(clip.op)]
    private val answer = Op.Say(ContactId("ash"), Body.Text("Heard it."))
    private val pack =
        EpisodePack(source.header, listOf(Op.Enter(context), note, note, answer, Op.Lock("Done", true)))
            .withAssets(false, listOf(clip.copy(op = 1), clip.copy(op = 2)))
            .withHashes()

    @Test
    fun aFingerOnTheWaveChoosesWhereTheNoteBeginsBeforeItsFirstPlay() =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .last(),
                ),
            )
            session.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            val rows =
                session.state.value.view
                    .items(context)
                    .map { it as Item.Bubble }
            val (first, second) = rows.zip(pack.header.assetRefs) { row, ref -> VoiceTarget(context.id, row, ref) }
            val media = media(session)
            media.seek(first, PLACE)
            assertEquals(PLACE, media.positionMs(first))
            assertEquals(0L, media.positionMs(second))
            media.toggle(first, 1f)
            assertEquals(PLACE, media.positionMs(first))
            media.seek(second, PLACE / 2)
            assertEquals(PLACE / 2, media.positionMs(second))
            assertEquals(0L, media.positionMs(first))
            media.close()
        }

    private fun media(session: TitleSession): SessionMedia {
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry(this)
            }
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        val photos =
            object : PhotoServices {
                override val images: PhotoSlot get() = error("No picture here")
            }
        val catalog = VoiceCatalog(title, pack)
        val player =
            PackAudio(
                RuntimeEnvironment.getApplication(),
                owner.lifecycle,
                title.manifest.id,
                catalog.clips,
            ) { _, _, _ ->
                Outcome.Err(emptyList())
            }
        return SessionMedia(photos, session, owner.lifecycle, catalog, player)
    }

    private companion object {
        const val ROOT = "build/titles/mini"
        const val PLACE = 600L
    }
}

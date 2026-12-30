package studio.apps.files

import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocumentLineText
import studio.apps.files.paper.ReaderPlay
import studio.apps.files.paper.read
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What he read on one evening he opens on the next, on the screen itself: the same name in the list, the same words behind it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HeldPaperTest {
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, Packs, { AtomicStore(Disk()) }, clock, dispatcher, dispatcher, autoSend = true)
            },
            { MutableStateFlow(Unit) },
        )

    @Test
    fun aPaperOfTheFirstEveningIsReadOnTheSecond() =
        time.use {
            var opened: TitleSession? = null
            time.scope.launch { opened = time.director.open(Packs.title.manifest.id).getOrNull() }
            time.advance(AT_ONCE)
            val session = checkNotNull(opened)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.settle()
            val first = session.reads(REGISTER)
            assertTrue("Kept by I. Odell" in first, "$first")

            session.finish()
            session.intent(Intent.StartEpisode(SECOND))
            time.advance(AT_ONCE)
            session.settle()
            assertEquals(SECOND, session.state.value.episode.episode)
            assertEquals(first, session.reads(REGISTER))
            val repair = session.reads("Repair note")
            assertTrue("Runs fast, eight to twelve minutes" in repair, "Fenn slid it over the table: $repair")
            session.intent(Intent.Close)
            time.advanceUntilIdle()
        }

    /** Opens the paper by its name in the list, and hears every line that stands on the glass. */
    private fun TitleSession.reads(name: String): List<String> {
        val pack = Packs.read(state.value.episode.episode)
        val app =
            Packs.title.manifest.apps
                .single { it.kind == "files" }
        intent(Intent.Focus(OpContext.InApp(app.id)))
        time.advanceUntilIdle()
        val plugin = filesApp(this, Packs.title, pack, EmptyCoroutineContext)
        val host = Packs.title.filesHost(this)
        var lines = emptyList<String>()
        ViewFrames().read({ plugin.Screen(AppRoute(app.id), host) }) {
            press(name)
            lines = lines()
        }
        host.close()
        return lines
    }

    private fun ReaderPlay.lines(): List<String> = nodes().mapNotNull { it.config.getOrNull(DocumentLineText) }

    /** A tool that stays open goes first, or he would have shown her nothing. */
    private fun TitleSession.finish() {
        repeat(LIMIT) {
            if (state.value.status == SessionStatus.EPISODE_ENDED) return
            val frame = state.value
            val question = checkNotNull(frame.window ?: frame.interaction) { "${frame.director}" }.index
            val options = Packs.read(frame.episode.episode).interactions[question].options
            val right = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
            intent(Intent.Play(Input.Choose(question, right.coerceAtLeast(ANY))))
            settle()
        }
        error("The evening has no end")
    }

    private fun TitleSession.settle() {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val frame = state.value
            check(frame.lastRejection == null) { "${frame.lastRejection}" }
            val director = frame.director
            when {
                frame.status == SessionStatus.EPISODE_ENDED -> return
                director.locked -> intent(Intent.Unlock(director.notices.lastOrNull()))
                director.mode == DirectorMode.WAITING_FOCUS -> intent(Intent.Focus(director.notices.last().context))
                director.mode == DirectorMode.IDLE -> return
            }
        }
        error("The evening did not come to rest: ${state.value.director}")
    }

    private companion object {
        const val REGISTER = "Night register, page 40"
        const val SECOND = 2
        const val ANY = 0
        const val AT_ONCE = 0L
        const val LIMIT = 256
    }
}

private object Packs : PackSource {
    private const val ROOT = "build/titles/p70"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$ROOT/title.pack")).getOrNull())

    fun read(number: Int): EpisodePack =
        checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$ROOT/s1/e0$number.pack")).getOrNull())

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey) = Outcome.Ok(read(key.episode))

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("No picture is asked for")
}

private class Disk : FileSpace {
    private val bytes = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = bytes[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        this.bytes[name] = bytes.copyOf()
    }

    override fun sync(name: String) = check(name in bytes)

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        bytes[to] = bytes.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        bytes.remove(name)
    }

    override fun list() = bytes.keys.sorted().toPersistentList()
}

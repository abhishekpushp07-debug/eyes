package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.script.model.AppDef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack
import studio.surfaces.search.SearchFeedback
import studio.testkit.VirtualDirector
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.MessageLinks
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class EpisodeAppsTest {
    @Test
    fun everyEpisodeDestinationInstallsAWorkingAppIncludingRecorderReplies() =
        runTest {
            val id = referenceId()
            val packs = TestPacks(listOf(id))
            val title = packs.installed(id)
            var episodes = NONE
            var recorderReplies = NONE
            for (season in title.manifest.seasons) {
                for (entry in season.episodes) {
                    val key = EpisodeKey(id, season.id, entry.number)
                    val pack = assertNotNull(packs.episode(key).getOrNull())
                    recorderReplies += walk(title, pack)
                    episodes++
                }
            }
            assertEquals(EPISODES, episodes)
            assertTrue(recorderReplies > NONE, "The second episode must exercise a Recorder reply")
        }

    private fun walk(
        title: TitlePack,
        pack: EpisodePack,
    ): Int =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val dispatcher = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val tools = PlaybackTools(MessageLinks(), dispatcher, SearchFeedback(time.director))
            val installed = PluginWiring.install(title, pack, time.director, tools)
            checkDestinations(title, pack, installed)
        }

    // Walk the compiled stream so that alternate routes are checked even if the chosen answers skip them.
    private fun checkDestinations(
        title: TitlePack,
        pack: EpisodePack,
        installed: Plugins,
    ): Int {
        val apps = installed.launcher(title.manifest.apps).associateBy { it.id }
        val hosts = title.cast.threads.associate { it.id to it.host }
        var current: AppDef? = null
        var replies = NONE
        for (op in pack.ops) {
            if (op is Op.Enter) {
                current =
                    when (val context = op.context) {
                        is OpContext.InThread -> apps.getValue(hosts.getValue(context.id))
                        is OpContext.InApp -> apps.getValue(context.id)
                        OpContext.InScene -> null
                    }
                current?.let { assertPlayable(installed, it) }
            }
            if (current?.kind == RECORDER && pack.recorderReply(op)) replies++
        }
        return replies
    }

    private fun EpisodePack.recorderReply(op: Op): Boolean =
        header.episode == SECOND && op is Op.Ask && interactions[op.interaction].present == Presentation.REPLY

    private fun assertPlayable(
        installed: Plugins,
        app: AppDef,
    ) {
        val plugin = assertNotNull(installed.app(app.kind))
        assertFalse(plugin is PlaceholderApp, "Placeholder installed for ${app.kind}")
        assertEquals(app.kind, plugin.kind)
        if (app.kind == RECORDER) {
            assertSame(Icons.Mic, plugin.defaultIcon)
            assertEquals("app.$RECORDER", plugin.labelKey)
        }
    }

    private companion object {
        const val NONE = 0
        const val RECORDER = "recorder"
        const val SECOND = 2
        const val EPISODES = 6
    }
}

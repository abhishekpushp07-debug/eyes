package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinDropRowShotsTest {
    @Test
    fun aGrantedCardRemainsInItsConversation() {
        val plan = ProofPacks()
        ExchangeSlot(plan.title, plan.episode).use { slot ->
            val session = slot.open()
            try {
                slot.replayTo(session, plan.episode, Presentation.PROOF)
                val frame = session.state.value
                val drops =
                    plan.title.cast.threads.mapNotNull { thread ->
                        val rows = frame.view.items(OpContext.InThread(thread.id))
                        if (rows.none { it is Item.Bubble }) return@mapNotNull null
                        rows.filterIsInstance<Item.PinDrop>().lastOrNull()?.let { thread to it }
                    }
                val (thread, drop) = drops.maxBy { it.second.seq }
                assertEquals(drop, frame.pinArrival(drop.pin)?.row)
                val title =
                    plan.episode.pins
                        .single { it.id == drop.pin }
                        .title
                val route = AppRoute(thread.host, thread.id, drop.seq.toLong())
                session.intent(Intent.Focus(OpContext.InThread(thread.id)))
                slot.timer.advanceUntilIdle()
                val proof = ProofShotPicker(plan.episode, session.selectors)
                val chat = InstalledChat(session, plan.title, plan.episode, tools = ChatTools(proof = proof))
                chat.host.use { slot.captureRow(it, route, title) }
                assertEquals(frame.committedInputs, session.state.value.committedInputs)
            } finally {
                slot.release(session)
            }
        }
    }

    private fun ExchangeSlot.captureRow(
        host: AppPluginHost,
        route: AppRoute,
        title: String,
    ) {
        val app =
            host.title.manifest.apps
                .single { it.id == route.app }
        val plugin = ChatPlugins.forTitle(host.title).single { it.kind == app.kind }
        val config = ShotConfig.PhoneTall
        val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
        lateinit var frame: Bitmap
        withConversation(viewport, {
            CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
                StudioTheme(dark = config.dark, reduceMotion = true) { plugin.Screen(route, host) }
            }
        }) { view ->
            timer.advanceUntilIdle()
            view.layoutChat()
            val visible = view.chatNodes().filterNot { it.boundsInRoot.isEmpty }
            assertTrue(visible.any { it.config.contains(SemanticsActions.OnLongClick) })
            val text = visible.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
            assertEquals(listOf(title), text.filter { it == title })
            frame = view.captureChat()
        }
        frame.captureInstalled("pin-drop-row", config)
    }
}

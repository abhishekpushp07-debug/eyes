// Fixed mdpi phone and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.script.model.ir.Target as ActionTarget

internal fun ComposeView.advanceAction(time: MediaSession) {
    settleChat(36)
    time.advance(0)
    settleChat(36)
}

internal fun ComposeView.tapRow() {
    val row = listRows().single()
    assertTrue(assertNotNull(row.config[SemanticsActions.OnClick].action)())
}

internal fun ComposeView.openShade() {
    val open =
        chatNodes().firstNotNullOf { node ->
            node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
        }
    assertTrue(open.action())
    settleChat(36)
}

internal fun ComposeView.dismissShade() {
    (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
    settleChat(36)
}

internal fun MediaSession.mountChat(
    fixture: MediaSessionFixture,
    publish: (PhoneFrameTag?) -> Unit,
    episode: EpisodePack = fixture.pack,
    tools: ChatTools = ChatTools(),
    inspect: (ComposeView) -> Unit,
) {
    val demo = fixture.title
    val graph = InstalledChat(director, demo, episode, tools = tools)
    val plugins = Plugins(ChatPlugins.forTitle(demo), listOf(ExchangeSheet))
    val phone = PhoneInstallation(director, demo, plugins, clock) { graph.services }
    graph.host.use {
        withConversation(ChatViewport(412, 915, 1.3f), {
            StudioTheme(demo.manifest.phone, reduceMotion = true) {
                CompositionLocalProvider(LocalPhoneFrame provides publish) {
                    StoryPhone(phone, { null }, emit = {}, leave = {})
                }
            }
        }, inspect)
    }
}

internal fun MediaSessionFixture.threadActionPack(): EpisodePack {
    val app = cast.threads.single().host
    val option = OptionDef("Open", targets = listOf(ActionTarget.Thread(thread)))
    val action = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Open", null, listOf(option))
    val source = pictureAction("wide")
    val ops =
        source.ops.take(4) + Op.Enter(OpContext.InApp(app)) + Op.Ask(0) +
            Op.Enter(context) + source.ops.drop(5)
    return EpisodePack(source.header, ops, listOf(action)).withAssets(false, source.header.assetRefs).withHashes()
}

internal fun ComposeView.pauseAndResumeChat() {
    val lifecycle = (context as ComponentActivity).lifecycle as LifecycleRegistry
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
}

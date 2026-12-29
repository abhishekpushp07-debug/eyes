package studio.app.book3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import studio.app.RootHost
import studio.app.titleLexicon
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Surface
import studio.ui.settings.panel.AfterEpisode
import studio.ui.settings.panel.DoorScreen
import studio.ui.settings.panel.Reply

/** What stands before the library now. A step that has nothing more to show makes room by itself. */
@Composable
internal fun PanelStepScreen(
    host: RootHost,
    steps: PanelSteps,
    step: PanelStep,
) {
    when (step) {
        is PanelStep.Door -> {
            // The title itself is still sealed, so its door bears the name under which the app lies on his phone.
            val context = LocalContext.current
            val name = remember(context) { context.applicationInfo.loadLabel(context.packageManager).toString() }
            StudioTheme { DoorScreen(name, step.state, step.keyLost) { steps.done(step) } }
        }

        is PanelStep.Answers -> {
            LaunchedEffect(step.state.reply) { if (step.state.reply == null) steps.done(step) }
            InWordsOf(host, step) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(Studio.dimens.space12), Alignment.Center) {
                    Reply(step.state)
                }
            }
        }

        is PanelStep.Questions -> {
            LaunchedEffect(step.state.question) { if (step.state.question == null) steps.done(step) }
            InWordsOf(host, step) { AfterEpisode(step.state) }
        }
    }
}

/** Behind the door the panel speaks the language of the title. */
@Composable
private fun InWordsOf(
    host: RootHost,
    step: PanelStep,
    content: @Composable () -> Unit,
) {
    val packs = host.graph.packs
    val pack by produceState<TitlePack?>(null, step) { value = packs.title(step.title).getOrNull() }
    StudioTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val title = pack ?: return@Surface
            val words = remember(title) { titleLexicon(title.lexicon, Words.of(title.manifest.locale)) }
            CompositionLocalProvider(LocalStudioLexicon provides words, content)
        }
    }
}

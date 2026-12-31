package studio.app.book3

import androidx.activity.compose.BackHandler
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
import studio.kernel.Lexicon
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.script.model.Words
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
    // While his title is being read nothing stands here yet, and what lies underneath is not to be changed unseen.
    if (step !is PanelStep.Door) BackHandler {}
    when (step) {
        is PanelStep.Door -> {
            // The title itself is still sealed, so its door bears the name under which the app lies on his phone.
            val context = LocalContext.current
            val name = remember(context) { context.applicationInfo.loadLabel(context.packageManager).toString() }
            InWordsOf(host, step.title) { DoorScreen(name, step.state, step.again) { steps.done(step) } }
        }

        is PanelStep.Answers -> {
            LaunchedEffect(step.state.reply) { if (step.state.reply == null) steps.done(step) }
            InWordsOf(host, step.title) {
                BackHandler { step.state.run { reply?.let(::putAway) } }
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(Studio.dimens.space12), Alignment.Center) {
                    Reply(step.state)
                }
            }
        }

        is PanelStep.Questions -> {
            LaunchedEffect(step.state.question) { if (step.state.question == null) steps.done(step) }
            InWordsOf(host, step.title) {
                BackHandler {
                    step.state.putOff()
                    steps.done(step)
                }
                AfterEpisode(step.state)
            }
        }
    }
}

/** The panel speaks the language of the title, at its door too. */
@Composable
internal fun InWordsOf(
    host: RootHost,
    title: TitleId,
    content: @Composable () -> Unit,
) {
    val lexicon by produceState<Lexicon?>(null, title) { value = host.wordsOf(title) }
    StudioTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val words = lexicon ?: return@Surface
            CompositionLocalProvider(LocalStudioLexicon provides words, content)
        }
    }
}

/** A title that waits for its invitation, or that he has just left, cannot be read. Its seal names its language. */
internal suspend fun RootHost.wordsOf(id: TitleId): Lexicon {
    val title =
        graph.packs.title(id).getOrNull()
            ?: return Words.of((graph.packs as? AssetPackSource)?.lock(id)?.language)
    return titleLexicon(title.lexicon, Words.of(title.manifest.locale))
}

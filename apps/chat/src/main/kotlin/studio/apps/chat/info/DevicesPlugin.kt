package studio.apps.chat.info

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/**
 * The page of devices as the place where the story's question about it is answered. When the page cannot take every
 * answer, [fallback] has the question. Back answers nothing: the question waits in the bar of the phone.
 */
public class DevicesPlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    override val kind: String = "devices"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val question = request.interaction
        val words = Studio.lexicon
        // The page stays as it was while it closes, although the question is already gone.
        val page = remember(session, question, words) { session.state.value.devicesPage(words) }
        if (page.question != question.index) {
            fallback.Surface(request, host)
            return
        }
        devicesPage(page, words, host::dismiss, { answer, _ -> host.choose(answer) }, question.prompt)
    }
}

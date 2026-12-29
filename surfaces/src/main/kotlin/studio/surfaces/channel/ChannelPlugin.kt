package studio.surfaces.channel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import studio.engine.query.Watch
import studio.engine.query.routeAnswer
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** Draws who or which conversation a way leads to, as the chats show them. [last] stands under it. */
public fun interface WayFace {
    @Composable
    public fun Face(
        way: Target,
        last: String,
    )
}

/**
 * What the player is about to say, and every way he can say it. One tap sends it, Back keeps the words where they are.
 * The [fallback] is for a question that names no way at all: its answers are an ordinary list, and the card shows it. With
 * ways but without words the card would be empty. No player meets that, because the compiler refuses such an episode.
 */
public class ChannelPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val fallback: SurfacePlugin,
    private val face: WayFace,
) : SurfacePlugin {
    override val kind: String = "channel"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state = session.state.collectAsState().value
        val question = request.interaction
        // The page stays as it was while it closes, although the question is already gone.
        val asked = remember(session, question) { Watch.channel(state)?.takeIf { it.question == question.index } }
        val inPerson = Studio.lexicon.text(P53Words.IN_PERSON)
        val ways = remember(asked, inPerson) { asked?.rows(title, inPerson).orEmpty() }
        if (asked == null || ways.isEmpty()) {
            fallback.Surface(request, host)
            return
        }
        val missed = LocalAnswerMiss.current
        channelSheet(question.prompt, asked.words, ways, face) { way ->
            session.routeAnswer(
                session.state.value,
                Input.Submit(question.index, way),
                missed,
            ) { host.submit(it.target) }
        }
    }
}

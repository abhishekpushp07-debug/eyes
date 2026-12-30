package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.engine.place.Places
import studio.engine.place.Places.Slip
import studio.engine.place.slip
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/**
 * A question that is answered in a place: with a touch, a stand or a length. Without the place in his hands the player
 * gets the [fallback]. After too many misses the phone offers the written answers itself, as for every tool.
 */
public class PlacePlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    private val media: @Composable (PlaceRef) -> PlaceMedia,
) : SurfacePlugin {
    override val kind: String = "place"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val asked =
            remember(frame, request) {
                Places.held(frame).firstNotNullOfOrNull { place ->
                    Places
                        .question(frame, place)
                        ?.takeIf { it.interaction == request.interaction.index }
                        ?.let { place to it.ask }
                }
            }
        if (asked == null) {
            fallback.Surface(request, host)
            return
        }
        val (place, ask) = asked
        val shown = media(place)
        val open = rememberOpenPlace(place, ask, shown.means(place), rememberMemory(session, frame))
        val miss = LocalAnswerMiss.current
        val deeds =
            remember(frame, request, host, miss) {
                val delivery = PlaceDelivery(session, frame, host, miss)
                PlaceDeeds(
                    session.slips(frame, place),
                    request.interaction.prompt,
                    onBack = host::dismiss,
                    onAnswer = delivery::submit,
                )
            }
        PlaceSheet(open, shown, deeds)
    }
}

/** A place on the page of its pin, without a question. Without [onFile] a file has its name here and no button. */
@Composable
public fun PlaceVisit(
    session: TitleSession,
    place: PlaceRef,
    media: PlaceMedia,
    onFile: ((AssetId) -> Unit)? = null,
) {
    val frame by session.state.collectAsState()
    val open = rememberOpenPlace(place, null, media.means(place), rememberMemory(session, frame))
    val deeds = remember(frame, place, onFile) { PlaceDeeds(session.slips(frame, place), onFile = onFile) }
    PlaceSheet(open, media, deeds)
}

@Composable
private fun rememberMemory(
    session: TitleSession,
    frame: SessionState,
): PlaceMemory = remember(session, frame.playback) { PlaceMemory.of(session) }

private fun TitleSession.slips(
    frame: SessionState,
    place: PlaceRef,
): (String) -> Slip? = { spot -> Places.slip(frame, place, spot, revealedFiles(frame)) }

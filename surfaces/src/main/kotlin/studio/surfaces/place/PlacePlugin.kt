package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import studio.engine.place.Places
import studio.engine.place.Places.Slip
import studio.engine.place.lengths
import studio.engine.place.slip
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.ToolChoices

/**
 * A question that is answered in a place: with a touch, a stand or a length. Without the place in his hands the player
 * gets the [fallback]. After too many misses it shows the written answers too: the phone offers them outside, and the
 * room inside, by the same [choices].
 */
public class PlacePlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    private val choices: ToolChoices? = null,
    private val media: @Composable (PlaceRef) -> PlaceMedia,
) : SurfacePlugin {
    override val kind: String = "place"

    /** What a question asks in which place. */
    private class Asked(
        val place: PlaceRef,
        val ask: Places.Ask,
    )

    /** While the story is away for a moment it asks nothing. He keeps his room and what he has in his hand. */
    private class Room {
        private var last: Asked? = null

        private var earned = false

        fun of(now: Asked?): Asked? = now?.also { last = it } ?: last

        /** What his misses have earned is not taken from him again. */
        fun offers(now: Boolean): Boolean {
            earned = earned || now
            return earned
        }
    }

    private fun asked(
        frame: SessionState,
        question: Int,
    ): Asked? =
        Places.held(frame).firstNotNullOfOrNull { place ->
            Places.question(frame, place)?.takeIf { it.interaction == question }?.let { Asked(place, it.ask) }
        }

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val question = request.interaction.index
        val room = remember(frame.playback, question) { Room() }
        val asked = remember(room, frame) { room.of(asked(frame, question)) }
        if (asked == null) {
            fallback.Surface(request, host)
            return
        }
        val place = asked.place
        val shown = media(place)
        val open = rememberOpenPlace(place, asked.ask, shown.means(place), rememberMemory(session, frame))
        session.Keeps(frame, open)
        val yes = session.rememberDelivery(frame, question, host)
        // Nobody confirms what is not asked any more, and he is told why.
        val over = Studio.lexicon.text(P68Words.ASK_OVER).takeIf { frame.interaction?.index != question }
        val deeds =
            remember(frame, request, host, yes, over) {
                PlaceDeeds(
                    session.slips(frame, place),
                    over ?: request.interaction.prompt,
                    onBack = host::dismiss,
                    onAnswer = if (over == null) yes::submit else null,
                )
            }
        val offers = room.offers(earned(frame, request))
        var reads by rememberSaveable(question) { mutableStateOf(false) }
        WithWritten(
            reads = reads && offers && over == null,
            back = { reads = false },
            answers = { fallback.Surface(request, remember(request, host, yes) { written(request, host, yes) }) },
        ) {
            PlaceSheet(open, shown, deeds, { reads = true }.takeIf { offers && over == null })
        }
    }

    private fun earned(
        frame: SessionState,
        request: SurfaceRequest,
    ): Boolean = request.interaction.options.isNotEmpty() || choices?.options(frame).orEmpty().isNotEmpty()

    /**
     * The card names an answer by its place in the list. The phone knows the published ones by it. What only his misses
     * have shown is handed in by the same [choices] that offered it.
     */
    private fun written(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
        yes: PlaceDelivery,
    ): SurfaceHost<Target> =
        object : SurfaceHost<Target> by host {
            override fun choose(optionIndex: Int) =
                yes.whenItWaits {
                    val now = session.state.value
                    if (request.interaction.options.isNotEmpty()) {
                        host.choose(optionIndex)
                    } else {
                        choices?.options(now)?.getOrNull(optionIndex)?.let { choices.confirm(now, it) {} }
                    }
                }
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
    session.Keeps(frame, open)
    val deeds = remember(frame, place, onFile) { PlaceDeeds(session.slips(frame, place), onFile = onFile) }
    PlaceSheet(open, media, deeds)
}

/** What he keeps lies in his save. From there it comes into the room, and every change goes there. */
@Composable
private fun TitleSession.Keeps(
    frame: SessionState,
    open: OpenPlace,
) {
    val names = remember(frame, open) { Places.lengths(frame, open.place) }
    val full = remember(this, frame) { !selectors.canSavePin() }
    LaunchedEffect(this, open, names, full) {
        open.keeps(names, full) { name, on -> intent(Intent.KeepLength(name, on)) }
    }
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

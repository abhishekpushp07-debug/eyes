package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.FilmKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op

/** A film that a message cannot carry is told while it is still a line of the script, not when it has been shot. */
internal object LongFilms : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            episode.pack.ops.zip(episode.sources.refs).mapNotNull { (op, ref) ->
                val film = ((op as? Op.Say)?.body as? Body.Media)?.takeIf { it.kind == "video" }
                val seconds = film?.seconds ?: return@mapNotNull null
                val most = FilmKind.CLIP.seconds
                val message = "This film runs $seconds seconds, and a message carries $most."
                if (seconds > most) Problem(ProblemCode.STORY_FILM_LONG, Severity.WARNING, message, ref) else null
            }
        }
}

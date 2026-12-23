package studio.script.compiler.resolve

import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

/** Author material for art reports and development placeholders. */
public data class ArtBrief(
    val text: String,
    val ref: SourceRef,
    val target: SourceRef,
)

/** A trailing builder note has no following target. */
public data class BuilderNote(
    val text: String,
    val ref: SourceRef,
    val target: SourceRef?,
)

public data class NoteBindings(
    val art: List<ArtBrief>,
    val notes: List<BuilderNote>,
)

public object NoteBinder {
    private const val LOOKBACK = 3

    public fun bind(
        episode: EpisodeAst,
        contexts: Map<SourceRef, Context>,
        media: Map<SourceRef, MediaMessage>,
    ): Checked<NoteBindings> {
        val art = mutableListOf<ArtBrief>()
        val notes = mutableListOf<BuilderNote>()
        val warnings = mutableListOf<Problem>()
        val previous = ArrayDeque<Item>()
        val pending = mutableListOf<Item.Note>()
        for (item in episode.items) {
            when {
                item is Item.Note && item.isArt -> {
                    val target =
                        previous.lastOrNull { candidate ->
                            contexts.getValue(candidate.ref) == contexts.getValue(item.ref) &&
                                (candidate is Item.Pin || media[candidate.ref]?.media?.isNotEmpty() == true)
                        }
                    if (target == null) {
                        warnings.add(
                            Problem(
                                ProblemCode.SEMANTIC_ART_UNBOUND,
                                Severity.WARNING,
                                "Place the art note within three items after a pin or media message in this context.",
                                item.ref,
                            ),
                        )
                    } else {
                        art.add(ArtBrief(item.text.removePrefix("ART:").trim(), item.ref, target.ref))
                    }
                }

                item is Item.Note -> {
                    pending.add(item)
                }

                else -> {
                    pending.mapTo(notes) { BuilderNote(it.text, it.ref, item.ref) }
                    pending.clear()
                    previous.addLast(item)
                    if (previous.size > LOOKBACK) previous.removeFirst()
                }
            }
        }
        pending.mapTo(notes) { BuilderNote(it.text, it.ref, null) }
        return Checked(NoteBindings(art.toList(), notes.toList()), warnings)
    }
}

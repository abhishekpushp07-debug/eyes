package studio.script.compiler.report

import studio.kernel.SourceRef

public enum class NeedKind { PROMPT, SCREEN, EVENT, PICTURE, SOUND, FILM, PHONE, PAPER, NOTE, TABLE, ANSWER }

public sealed interface NeedState {
    public data object Ready : NeedState

    /** It plays as plain text until this phase is built. */
    public data class Planned(
        val phase: Int,
    ) : NeedState

    /** Nobody knows it, so somebody has to look at it. */
    public data object New : NeedState
}

/**
 * One thing a beat asks of the phone, at its line. [name] is the platform's word for it, or the word of a tool
 * nobody knows, and never a sentence of the story. [bound] is true when it plays and a binding file says how; most
 * lines play from their words alone and need no binding.
 */
@Suppress("LongParameterList")
public data class Need(
    val kind: NeedKind,
    val name: String,
    val episode: Int,
    val ref: SourceRef,
    val state: NeedState,
    val bound: Boolean,
)

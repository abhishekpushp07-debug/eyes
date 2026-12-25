package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import studio.engine.director.Cue
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.pack.TitlePack
import studio.ui.phone.shell.ShellCueOverrides

/** A missing channel keeps the live default or contact tone. An empty value silences only that channel. */
@Immutable
public data class DirectedOverride(
    public val sound: String?,
    public val touch: String?,
)

/** The live stream owns these cues. Resolve only explicit, validated changes for the active installation. */
public class DirectedNotices(
    title: TitlePack,
    overrides: ShellCueOverrides,
) {
    private val kinds = NoticeKinds(title)
    private val table = overrides.notifications

    public fun resolve(
        cue: Cue,
        state: SessionState,
    ): DirectedOverride? {
        val kind =
            when (cue.id) {
                "message.incoming", "message.elsewhere" -> {
                    kinds.conversation(cue.context)
                }

                "member.removed" -> {
                    NoticeKind.REMOVAL
                }

                "reminder" -> {
                    NoticeKind.REMINDER
                }

                "call" -> {
                    val item = state.view.items(cue.context).lastOrNull() as? Item.Pill
                    kinds.callKind(item?.event?.kind) ?: return null
                }

                else -> {
                    return null
                }
            }
        val place =
            when {
                state.director.locked -> Situation.LOCKED
                state.director.focus == cue.context -> Situation.FOCUSED
                else -> Situation.ELSEWHERE
            }
        return table.overrideFor(CueKey(kind, place))
    }
}

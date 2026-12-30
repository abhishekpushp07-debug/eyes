package studio.engine.query

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.Composing
import studio.engine.director.DraftGhost
import studio.engine.director.ItemsPrefix
import studio.engine.director.ReadyToSend
import studio.engine.director.Receipt
import studio.engine.director.Typing
import studio.engine.edit.worded
import studio.engine.session.SessionState
import studio.engine.world.Ctx
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind

@Suppress("LongParameterList")
public data class ThreadRow(
    val id: ThreadId,
    val title: String,
    val kind: ThreadKind,
    val preview: String,
    val unread: Int,
    val at: StoryInstant?,
    val typing: Boolean,
    val receipt: Receipt?,
)

public data class Timeline(
    val items: ItemsPrefix,
    val typing: Typing?,
    val composing: Composing?,
    val ready: ReadyToSend?,
    val draft: DraftGhost?,
)

internal fun SessionState.timeline(ctx: Ctx): Timeline =
    Timeline(
        view.worded(ctx),
        director.visibleTyping[ctx]?.takeIf { it.context == ctx },
        director.composing?.takeIf { it.context == ctx },
        director.ready?.takeIf { it.context == ctx },
        director.draft?.takeIf { it.context == ctx },
    )

public data class Pins(
    val held: PersistentSet<PinId>,
    val offered: PersistentSet<PinId>,
    val saved: PersistentSet<PlayerPin>,
    /** What the player calls the lines he kept, by the id of the pin. */
    val names: PersistentMap<String, String> = persistentMapOf(),
)

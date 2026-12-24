package studio.engine.query

import kotlinx.collections.immutable.PersistentSet
import studio.engine.director.Composing
import studio.engine.director.DraftGhost
import studio.engine.director.ItemsPrefix
import studio.engine.director.ReadyToSend
import studio.engine.director.Receipt
import studio.engine.director.Typing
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

public data class Pins(
    val held: PersistentSet<PinId>,
    val offered: PersistentSet<PinId>,
    val saved: PersistentSet<PlayerPin>,
)

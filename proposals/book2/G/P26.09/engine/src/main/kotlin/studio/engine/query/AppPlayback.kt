package studio.engine.query

import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.SysEvent

/** Verified title bindings by main operation in one pinned episode. Never infer a button from its label. */
public sealed class AppNotice(val app: AppId, val event: SysEvent) {
    public class Install(app: AppId, event: SysEvent, val by: String) : AppNotice(app, event)

    public class Permission(
        app: AppId,
        event: SysEvent,
        val dialog: Int,
        val allowOption: Int,
        names: Collection<String>,
    ) : AppNotice(app, event) {
        public val permissions: List<String> = buildList { addAll(names) }
    }
}

/** A director disclosure. Only attach the accepted choice and pre-input clock of the step that closed it. */
public class AppReveal(
    val index: Long,
    val emit: Emit,
    val choice: Input.Choose? = null,
    val decidedAt: StoryInstant? = null,
)

/** Rebuild from the visible prefix of a single playback. Use director reveal order for occurrences. */
public fun revealedAppFacts(
    visibleApp: AppDef?,
    storage: String?,
    reveals: Iterable<AppReveal>,
    through: Long,
    notices: Map<Int, AppNotice>,
    question: InteractionDef?,
): AppFacts? {
    val app = visibleApp ?: return null
    val events = mutableListOf<AppEvent>()
    var previous = Long.MIN_VALUE
    var requested: AppNotice.Permission? = null
    var requestIndex = 0L
    var opened = false
    for (reveal in reveals) {
        val index = reveal.index
        if (index > through) break
        if (index <= previous) return null
        previous = index
        when (val emit = reveal.emit) {
            is Emit.ItemAdded -> {
                val pill = emit.item as? Item.Pill ?: continue
                if (pill.event.kind == "perm.request") {
                    requested = null
                    opened = false
                }
                val notice = notices[emit.pc] ?: continue
                if (notice.app != app.id) continue
                if (notice.event != pill.event) return null
                when (notice) {
                    is AppNotice.Install -> {
                        if (pill.event.kind != "app.notice" || notice.by.isBlank()) return null
                        events.add(AppEvent.Installed(app.id, index, pill.at ?: return null, notice.by))
                        requested = null
                        opened = false
                    }
                    is AppNotice.Permission -> {
                        if (pill.event.kind != "perm.request") return null
                        val time = pill.at ?: continue
                        events.add(AppEvent.Requested(app.id, index, time, notice.permissions))
                        requestIndex = index
                        requested = notice
                    }
                }
            }
            is Emit.Opened -> {
                val notice = requested ?: continue
                if (opened || emit.interaction != notice.dialog) {
                    requested = null
                    continue
                }
                opened = true
            }
            is Emit.Closed -> {
                val notice = requested ?: continue
                if (emit.interaction != notice.dialog) continue
                requested = null
                if (!opened) continue
                val choice = reveal.choice ?: continue
                val time = reveal.decidedAt ?: continue
                if (emit.how != CloseReason.CHOSEN || choice.interaction != notice.dialog || choice.option < 0) continue
                events.add(AppEvent.Answered(app.id, index, time, requestIndex, choice.option == notice.allowOption))
            }
            else -> Unit
        }
    }
    return appFacts(app, storage, events, through, question)
}

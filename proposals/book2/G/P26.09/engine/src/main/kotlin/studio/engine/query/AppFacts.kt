package studio.engine.query

import studio.kernel.AppId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** Immutable snapshot for one visible home icon. Only the panel target crosses the question boundary. */
@ConsistentCopyVisibility
public data class AppFacts internal constructor(
    val app: AppDef,
    val storage: String?,
    val install: Install?,
    val grants: List<Grant>,
    val answer: Details?,
) {
    public data class Install(val by: String, val day: StoryDate)

    public data class Grant(val permission: String, val at: StoryInstant)
}

/**
 * Adapter inputs for one playback in reveal order. Use the unique occurrence index of the
 * displayed dialog for requestIndex, even when retrying the same authored interaction.
 * A response is the player's recorded decision about the whole displayed permission list.
 */
public sealed class AppEvent(
    val app: AppId,
    val index: Long,
    val at: StoryInstant,
) {
    public class Installed(app: AppId, index: Long, at: StoryInstant, val by: String) : AppEvent(app, index, at)

    public class Requested(app: AppId, index: Long, at: StoryInstant, permissions: Collection<String>) :
        AppEvent(app, index, at) {
        public val permissions: Set<String> = buildSet { addAll(permissions.filter(String::isNotBlank)) }
    }

    public class Answered(app: AppId, index: Long, at: StoryInstant, val requestIndex: Long, val allowed: Boolean) :
        AppEvent(app, index, at)
}

/**
 * Supply the current installed icon (null when hidden), its title storage text and only a live,
 * answerable question. Built-in icons can lack an install notice. Never look up a future notice.
 * Rebuild at the current reveal index on rewind. Story clocks may repeat or go backwards.
 */
public fun appFacts(
    visibleApp: AppDef?,
    storage: String?,
    events: Iterable<AppEvent>,
    through: Long,
    question: InteractionDef?,
): AppFacts? {
    val app = visibleApp ?: return null
    var install: AppFacts.Install? = null
    val pending = mutableMapOf<Long, AppEvent.Requested>()
    val grants = linkedMapOf<String, AppFacts.Grant>()
    var previous = Long.MIN_VALUE
    for (event in events) {
        if (event.index > through) break
        if (event.index <= previous) return null
        previous = event.index
        if (event.app != app.id) continue
        when (event) {
            is AppEvent.Installed -> {
                install = AppFacts.Install(event.by, event.at.date)
                pending.clear()
                grants.clear()
            }
            is AppEvent.Requested -> pending[event.index] = event
            is AppEvent.Answered -> {
                val request = pending.remove(event.requestIndex) ?: continue
                if (event.allowed) {
                    for (permission in request.permissions) {
                        if (permission !in grants) grants[permission] = AppFacts.Grant(permission, event.at)
                    }
                }
            }
        }
    }
    val answer = if (question.acceptsAppDetails()) Details(Target.App(app.id)) else null
    return AppFacts(app, storage?.takeIf(String::isNotBlank), install, buildList { addAll(grants.values) }, answer)
}

// A different visible app is a legitimate miss. Never reveal which app or result an option names.
private fun InteractionDef?.acceptsAppDetails(): Boolean =
    this != null && present == Presentation.TOOL &&
        options.any { option -> option.targets.any { it is Details && it.of is Target.App } }

package studio.app

import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.CompositionLocalMap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.LexKeys

// Read JVM getters in the debug test only. Keep chat internals out of the app's production API.
private object RouteLocals {
    // The isolated C branch predates the joined route. Missing getters on a joined build must still fail.
    private val photos =
        try {
            Class.forName("studio.apps.chat.timeline.PhotoRouteKt")
        } catch (_: ClassNotFoundException) {
            null
        }
    private val composer = Class.forName("studio.apps.chat.composer.QuotePreviewKt")
    val route = photos?.local("getLocalPhotoRoute")
    val label = photos?.local("getLocalPhotoLabel")
    val quote = photos?.let { composer.local("getLocalCanQuote") }

    private fun Class<*>.local(name: String) = getMethod(name).invoke(null) as CompositionLocal<*>
}

private fun Boolean.bit() = if (this) YES else NO

private fun Any.flag(getter: String) = (javaClass.getMethod(getter).invoke(this) as Boolean).bit()

private fun SemanticsNode.locals() =
    layoutInfo.javaClass.getMethod("getCompositionLocalMap").invoke(layoutInfo) as CompositionLocalMap

private fun CompositionLocalMap.hasLabel() = RouteLocals.label?.let { this[it] } != null

private fun CompositionLocalMap.flags(): String {
    val route = RouteLocals.route?.let { this[it] }
    val permission =
        if (route == null) {
            RouteLocals.quote?.let { this[it] }
        } else {
            route.javaClass.getMethod("getCanReply").invoke(route)
        }
    val allowed = permission?.let { ((it as Function0<*>).invoke() as Boolean).bit() } ?: NO_ROUTE
    return "singleLabel=${hasLabel().bit()} route=${(route != null).bit()} " +
        "available=${route?.flag("available") ?: NO_ROUTE} replyShort=${route?.flag("getReplyShort") ?: NO_ROUTE} " +
        "photoShort=${route?.flag("getPhotoShort") ?: NO_ROUTE} canReply=$allowed"
}

// Keep raw ancestry even when a child loses both direct gestures. Never associate a sibling by bounds.
internal fun SemanticsNode.reportRoute(
    key: String,
    word: (String) -> String,
    report: (String) -> Unit,
) {
    val actions = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    if (actions.isEmpty()) return
    val reply = actions.count { it.label == word(LexKeys.LIVE_REPLY_ACTION) }
    val proof = actions.count { it.label == word(LexKeys.EVIDENCE_ATTACH) }
    val prefix = "routeEdge=$id $key reply=$reply proof=$proof"
    reportSample(prefix, locals(), report)
    reportChildren(prefix, report)
}

private fun SemanticsNode.reportChildren(
    prefix: String,
    report: (String) -> Unit,
) {
    for (child in children) {
        if (!child.config.getOrNull(SemanticsActions.CustomActions).isNullOrEmpty()) continue
        val locals = child.locals()
        if (locals.hasLabel() || SemanticsActions.OnClick in child.config ||
            SemanticsActions.OnLongClick in child.config
        ) {
            child.reportSample(prefix, locals, report)
        }
        child.reportChildren(prefix, report)
    }
}

private fun SemanticsNode.reportSample(
    prefix: String,
    locals: CompositionLocalMap,
    report: (String) -> Unit,
) {
    val owner = "$prefix node=$id placed=${layoutInfo.isPlaced.bit()}"
    val tap = (SemanticsActions.OnClick in config).bit()
    val hold = (SemanticsActions.OnLongClick in config).bit()
    report("$owner tap=$tap hold=$hold ${locals.flags()}")
    val route = RouteLocals.route?.let { locals[it] } ?: return
    report("bindingEdge=${owner.substringAfter('=')} ${route.binding().flags()}")
}

// available() short-circuits. Sample every guard independently without dispatching a message action.
private fun Any.binding(): Binding {
    val photos = field("photos")
    val rows = photos.read("getRows") as Map<*, *>
    val registered = rows[field("seq")] === this
    val child = read("getPhoto")
    val parent = read("getParent")
    val current = child?.read("getCurrent") as Function0<*>?
    val mounted = current?.invoke() as Boolean?
    return Binding(registered, photos.read("token") != null, mounted, child.exposure(), parent.exposure())
}

private class Binding(
    val registered: Boolean,
    val header: Boolean,
    val current: Boolean?,
    val photo: Int,
    val reply: Int,
) {
    fun flags() =
        "registered=${registered.bit()} header=${header.bit()} current=${current?.bit() ?: NO_ROUTE} " +
            "photoExposed=$photo replyExposed=$reply"
}

// A source wrapper can sit between the image and its Reply owner. Never search neighbouring messages.
internal fun SemanticsNode.messageReply(
    label: String,
    exposed: LayoutCoordinates? = null,
) = generateSequence(parent) { it.parent }
    .takeWhile { it.positionInRoot == positionInRoot && SemanticsProperties.VerticalScrollAxisRange !in it.config }
    .flatMap { owner ->
        val actions = owner.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        actions.filter { it.label == label }.map { owner to it.action }
    }.single()
    .also { (owner, _) ->
        check(owner.layoutInfo.isPlaced && owner.visibleAtCheckpoint())
        if (exposed != null) owner.checkPress(exposed)
    }

internal fun SemanticsNode.lockedReply(label: String) = lockedReply(label, revealed = false).second

internal fun SemanticsNode.lockedReply(
    label: String,
    revealed: Boolean,
): Pair<SemanticsNode, () -> Boolean> {
    val key = checkNotNull(RouteLocals.route)
    val route = checkNotNull(locals()[key])
    val (owner, callback) = messageReply(label, route.exposed("getParent"))
    check(owner.locals()[key] === route)
    checkPress(route.exposed("getPhoto"))
    val binding = route.binding()
    with(binding) {
        check(registered && header && current == true && photo == YES && reply == YES) { flags() }
    }
    System.out.appendLine(
        "noticeReply revealed=$revealed id=${owner.id} window=${owner.boundsInWindow} " +
            "touch=${owner.touchBoundsInRoot} first=${owner.shortSide()}",
    )
    if (!revealed || owner.shortSide() != null) {
        check(route.flag("getReplyShort") == YES)
        if (!revealed) check(route.flag("getPhotoShort") == YES)
        val option = checkNotNull(route.read("option"))
        check(option.flag("getCanReply") == NO)
        check(option.read("getDescription") == config[SemanticsProperties.ContentDescription].single())
    } else {
        owner.checkSize()
    }
    return owner to callback
}

internal class CachedReply(
    val rows: Any,
    val key: Long,
    val stale: List<() -> Boolean>,
)

// Require a retained Reply. A missing callback cannot prove that the cached one refused.
internal fun List<SemanticsNode>.cachedReply(label: String): CachedReply {
    val local = checkNotNull(RouteLocals.route)
    val (route, nodes) =
        filterNot { it.layoutInfo.isPlaced }
            .groupBy { it.locals()[local] }
            .entries
            .single { (candidate, _) ->
                candidate != null &&
                    with(candidate.binding()) {
                        registered && header && current == false && photo == NO && reply == NO
                    }
            }
    val source = checkNotNull(route)
    check(source.flag("available") == NO && source.read("option") == null)
    val retained =
        nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }.single { it.label == label }
    val stale =
        nodes.flatMap { node ->
            val config = node.config
            listOfNotNull(
                config.getOrNull(SemanticsActions.OnClick)?.action,
                config.getOrNull(SemanticsActions.OnLongClick)?.action,
            )
        } + retained.action
    return CachedReply(source.field("photos"), (source.field("seq") as Int).toLong(), stale)
}

internal fun SemanticsNode.returnedReply(
    row: CachedReply,
    label: String,
): (() -> Boolean)? {
    val route = locals()[checkNotNull(RouteLocals.route)] ?: return null
    if (route.field("photos") !== row.rows || (route.field("seq") as Int).toLong() != row.key) return null
    val actions = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    val reply = actions.singleOrNull { it.label == label } ?: return null
    check(route.flag("available") == YES)
    checkPress(route.exposed("getParent"))
    checkTarget()
    return reply.action
}

private fun Any.exposed(getter: String): LayoutCoordinates {
    val press = checkNotNull(checkNotNull(read(getter)).read("getPress"))
    return press.read("getExposed") as LayoutCoordinates
}

// Equal bounds and labels cannot distinguish two overlapping messages. Stay inside this layout's modifiers.
private fun SemanticsNode.checkPress(exposed: LayoutCoordinates) {
    val coordinates = layoutInfo.coordinates
    check(
        generateSequence(coordinates) { it.parentCoordinates }
            .takeWhile { it !== coordinates.parentLayoutCoordinates }
            .any { it === exposed },
    )
}

private fun Any?.exposure(): Int {
    val press = this?.read("getPress") ?: return NO_ROUTE
    return (press.read("getExposed") != null).bit()
}

private fun Any.field(name: String): Any =
    checkNotNull(javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this))

private fun Any.read(name: String): Any? = javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(this)

private const val YES = 1
private const val NO = 0
private const val NO_ROUTE = -1

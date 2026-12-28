package studio.app

import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.CompositionLocalMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.LexKeys

// Read JVM getters in the debug test only. Keep chat internals out of the app's production API.
private object RouteLocals {
    // The isolated C branch predates the joined route. Missing getters on a joined build must still fail.
    private val photos = source("PhotoRouteKt")
    private val composer = Class.forName("studio.apps.chat.composer.QuotePreviewKt")
    val route = photos?.local("getLocalPhotoRoute")
    val text = source("TextRouteKt")?.local("getLocalTextRoute")
    val label = photos?.local("getLocalPhotoLabel")
    val quote = photos?.let { composer.local("getLocalCanQuote") }

    private fun source(name: String) =
        try {
            Class.forName("studio.apps.chat.timeline.$name")
        } catch (_: ClassNotFoundException) {
            null
        }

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
) = reportRoute(key, word, {}, report)

internal fun SemanticsNode.reportRoute(
    key: String,
    word: (String) -> String,
    header: (Any) -> Unit,
    report: (String) -> Unit,
) {
    val actions = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    if (actions.isEmpty()) return
    val reply = actions.count { it.label == word(LexKeys.LIVE_REPLY_ACTION) }
    val proof = actions.count { it.label == word(LexKeys.EVIDENCE_ATTACH) }
    val source = "$id $key reply=$reply proof=$proof"
    val prefix = "routeEdge=$source"
    val locals = locals()
    reportSample(prefix, locals, report)
    if (reply != NO || proof != NO) {
        RouteLocals.text?.let { locals[it] }?.let { header(it.field("routes")) }
        report("accessEdge=$source node=$id placed=${layoutInfo.isPlaced.bit()} ${access(locals)}")
    }
    reportChildren(prefix, report)
}

// Sample the raw custom action's own locals. An absent binding cannot answer a dependent question.
private fun SemanticsNode.access(locals: CompositionLocalMap): String {
    val photo = RouteLocals.route?.let { locals[it] }
    val text = RouteLocals.text?.let { locals[it] }
    val hasPhoto = RouteLocals.route?.let { (photo != null).bit() } ?: NO_ROUTE
    val hasText = RouteLocals.text?.let { (text != null).bit() } ?: NO_ROUTE
    val presence = "photo=$hasPhoto photoOption=${photo.bound("option")} text=$hasText"
    return if (text == null) presence else "$presence ${textFlags(text)}"
}

private fun SemanticsNode.textFlags(text: Any): String {
    val routes = text.field("routes")
    val rows = routes.read("getTextRows") as Map<*, *>
    val registered = rows[text.read("getSeq")] === text
    val selection = text.read("getSelection")
    val press = selection?.read("getPress")
    val exposed = press?.read("getExposed") as LayoutCoordinates?
    val owner = exposed?.let { ownsPress(it).bit() } ?: NO_ROUTE
    val option = text.read("option")
    return "selection=${(selection != null).bit()} owner=$owner registered=${registered.bit()} " +
        "short=${text.flag("getShort")} header=${routes.bound("token")} token=${press.bound("getToken")} " +
        "visible=${press?.flag("visible") ?: NO_ROUTE} replyBound=${text.bound("getReply")} " +
        "labelBound=${text.bound("getLabel")} option=${(option != null).bit()} " +
        "optionReply=${option?.flag("getCanReply") ?: NO_ROUTE}"
}

private fun Any?.bound(getter: String) = if (this == null) NO_ROUTE else (read(getter) != null).bit()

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
    .also { (owner, callback) ->
        check(owner.layoutInfo.isPlaced && owner.visibleAtCheckpoint())
        if (exposed != null) {
            check(owner.ownsPress(exposed))
            // Descendant actions merge into a bound parent even when it owns only unrelated actions.
            val raw = checkNotNull(owner.root).semanticsOwner.getAllSemanticsNodes(false).single { it.id == owner.id }
            val actions = raw.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
            check(actions.singleOrNull { it.label == label }?.action === callback)
        }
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
    check(ownsPress(route.exposed("getPhoto")))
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

// Unplaced rows lose exposure. Match the labelled callback to the bound press modifier on the raw node.
internal fun List<SemanticsNode>.cachedReply(
    label: String,
    merged: List<SemanticsNode>,
): CachedReply {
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
    val owner = nodes.single { retained in it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
    val modifier = source.press("getParent").read("getModifier") as Modifier
    check(modifier.all { element -> owner.layoutInfo.getModifierInfo().any { it.modifier === element } })
    merged.checkMergedReply(label, retained.action, source, placed = false)
    val stale =
        nodes.flatMap { node ->
            val config = node.config
            listOfNotNull(
                config.getOrNull(SemanticsActions.OnClick)?.action,
                config.getOrNull(SemanticsActions.OnLongClick)?.action,
            )
        } + retained.action
    return CachedReply(source, (source.field("seq") as Int).toLong(), stale)
}

internal fun SemanticsNode.returnedReply(
    row: CachedReply,
    label: String,
    merged: List<SemanticsNode>,
): (() -> Boolean)? {
    val route = locals()[checkNotNull(RouteLocals.route)] ?: return null
    if (route !== row.route) return null
    val actions = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    val reply = actions.singleOrNull { it.label == label } ?: return null
    check(layoutInfo.isPlaced && route.flag("available") == YES)
    check(ownsPress(route.exposed("getParent")))
    checkTarget()
    merged.checkMergedReply(label, reply.action, route, placed = true)
    return reply.action
}

private fun List<SemanticsNode>.checkMergedReply(
    label: String,
    action: () -> Boolean,
    route: Any,
    placed: Boolean,
) {
    val owner =
        single { node ->
            val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
            actions.any { it.action === action }
        }
    val actions = owner.config[SemanticsActions.CustomActions]
    check(actions.single { it.label == label }.action === action)
    check(actions.single { it.action === action }.label == label)
    check(owner.locals()[checkNotNull(RouteLocals.route)] === route && owner.layoutInfo.isPlaced == placed)
    if (placed) owner.checkTarget()
}

private fun Any.press(getter: String) = checkNotNull(read(getter)?.read("getPress"))

private fun Any.exposed(getter: String) = press(getter).read("getExposed") as LayoutCoordinates

private fun Any?.exposure() = this?.read("getPress").bound("getExposed")

private fun Any.field(name: String): Any =
    checkNotNull(javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this))

internal fun Any.read(name: String): Any? = javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(this)

private const val YES = 1
private const val NO = 0
private const val NO_ROUTE = -1

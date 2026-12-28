package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows

// A cached row has no exposure token. Its raw action still belongs to the bound press.
@OptIn(InternalComposeApi::class)
internal fun checkCachedOwner(mount: ((SemanticsOwner) -> Unit, @Composable () -> Unit) -> Unit) {
    val timeline = "studio.apps.chat.timeline"
    val rows = Class.forName("$timeline.PhotoRoutes").create("synthetic", { true })
    val more = rows.javaClass.declaredMethods.single { it.name == "more" }
    val type = Class.forName("$timeline.PhotoRoute")
    val route = type.create(rows, SEQ, { true })
    val bindReply = type.declaredMethods.single { it.name == "bindReply" }
    val photo = type.declaredMethods.single { it.name == "bindPhoto" }
    val local = Class.forName("$timeline.PhotoRouteKt").getMethod("getLocalPhotoRoute").invoke(null)
    val provided = local.javaClass.getMethod("provides", Any::class.java).invoke(local, route) as ProvidedValue<*>
    val bounds = Class.forName("studio.apps.chat.PressBounds").constructors.single { it.parameterCount == ONE }

    fun press() = bounds.newInstance(mutableStateOf<Any?>(null))

    val reply = CustomAccessibilityAction("reply") { false }
    val other = CustomAccessibilityAction("other") { error("invoked") }
    val target = Modifier.size(SIDE.dp)
    for (moved in listOf(false, true)) {
        val bound = press()
        val image = press()

        fun verify(tree: SemanticsOwner) {
            val raw = tree.getAllSemanticsNodes(false)
            val merged = tree.getAllSemanticsNodes(true)
            val owner = merged.single { SemanticsActions.CustomActions in it.config }
            check(!owner.layoutInfo.isPlaced)
            check(owner.config[SemanticsActions.CustomActions] == listOf(other, reply))

            fun retained() = raw.cachedReply(reply.label, merged)

            if (moved) {
                assertThrows(IllegalStateException::class.java) { retained() }
            } else {
                check(retained().stale.single() === reply.action)
            }
        }

        mount(::verify) {
            Box(more.invoke(rows, target, press(), currentComposer, ZERO) as Modifier)
            CompositionLocalProvider(provided) {
                bindReply.invoke(route, bound, reply.action, currentComposer, ZERO)
                photo.invoke(route, image, reply.action, reply.action, reply.action, null, currentComposer, ZERO, ZERO)
                Layout(content = {
                    Box(
                        target.then(bound.read("getModifier") as Modifier).semantics(mergeDescendants = true) {
                            customActions = if (moved) listOf(other) else listOf(other, reply)
                        },
                    ) {
                        Box(target.semantics { if (moved) customActions = listOf(reply) })
                        Box(target.then(image.read("getModifier") as Modifier))
                    }
                }) { children, constraints ->
                    val child = children.single().measure(constraints)
                    layout(child.width, child.height) {}
                }
            }
        }
    }
}

private fun Class<*>.create(vararg args: Any): Any {
    val constructor = declaredConstructors.single { !it.isSynthetic }
    constructor.isAccessible = true
    return constructor.newInstance(*args)
}

private const val ZERO = 0
private const val ONE = 1
private const val SEQ = 2
private const val SIDE = 48

package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.query.argumentView
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.compare.places
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** A generated E1 overlay, with test-owned images, mounted through the public plugin. */
internal fun spokenComparison() {
    ToolSession(::comparisonFixture).use { phone ->
        val prompt = checkNotNull(phone.state.interaction)
        val request = SurfaceRequest(COMPARE, prompt)
        val view = checkNotNull(phone.state.argumentView(prompt))
        val tapped =
            view.fields
                .getValue("tapOn")
                .jsonPrimitive.content
        val spot =
            view.images
                .getValue(tapped)
                .places()
                .first()
        val host = SpokenTarget()
        val plugin = ComparePlugin(phone.session, host) { remember(it) { ImageBitmap(WIDTH, HEIGHT) } }
        spokenScreen({ plugin.Surface(request, host) }) {
            custom(Lexicons.defaults.text(LexKeys.COMPARE_DESCRIBE_EARLIER))
            custom(Lexicons.defaults.text(LexKeys.COMPARE_DESCRIBE_LATER))
            custom(spot.label)
            check(host.sent.isEmpty())
            pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
            val target = host.sent.single() as Target.Hotspot
            check(target.region == spot.id && phone.choice.options.any { target in it.targets })
        }
    }
}

internal fun comparisonFixture(source: EpisodePack): EpisodePack = comparisonFixture(source, null)

internal fun comparisonFixture(
    source: EpisodePack,
    missLine: String?,
    form: String? = null,
): EpisodePack {
    val id = source.interactions.indexOfFirst { it.tool == COMPARE }
    val pc = source.ops.indexOfFirst { it is Op.Ask && it.interaction == id }
    val original = source.direction.getValue("choice.$pc")
    val changed =
        mapOf("missLine" to missLine, "form" to form)
            .filterValues {
                it != null
            }.mapValues { JsonPrimitive(it.value) }
    val fields = JsonObject(original + changed)
    val refs = listOf("earlier", "later").map { AssetRef(fields.getValue(it).jsonPrimitive.content, "image", false) }
    val ops = listOf(Op.Ask(id), Op.Lock("End", true))
    val script =
        EpisodePack(
            source.header,
            ops,
            source.interactions,
            direction = source.direction + ("choice.$FIRST" to fields),
        )
    return script.withAssets(false, refs).withHashes()
}

internal class SpokenTarget :
    SurfaceHost<Target>,
    SurfacePlugin {
    override val kind = COMPARE
    val sent = mutableListOf<Target>()

    override fun submit(target: Target) {
        sent.add(target)
    }

    override fun choose(optionIndex: Int): Unit = error("Unexpected sheet selection")

    override fun dismiss(): Unit = error("Unexpected dismissal")

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ): Unit = error(FALLBACK_FAILURE)
}

private const val COMPARE = "compare"
private const val FIRST = 0
private const val WIDTH = 120
private const val HEIGHT = 90

private const val FALLBACK_FAILURE = "Unexpected fallback"

package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.ArgumentView
import studio.engine.query.argumentView
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.compare.ComparisonItem
import studio.surfaces.compare.ComparisonSelection
import studio.surfaces.compare.Place
import studio.surfaces.compare.comparisonKey
import studio.surfaces.compare.pickSaver
import studio.surfaces.compare.places
import studio.ui.phone.plugin.SurfaceRequest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ComparisonRestoreTest {
    @Test
    fun theNewScreenShowsTheRingButStillRequiresConfirmation() {
        ToolSession(::comparisonFixture).use { phone ->
            val before = phone.state
            val prompt = checkNotNull(before.interaction)
            val view = checkNotNull(before.argumentView(prompt))
            val (source, place) = firstPlace(view)
            val host = SpokenTarget()
            val plugin = ComparePlugin(phone.session, host) { remember(it) { ImageBitmap(WIDTH, HEIGHT) } }
            val request = SurfaceRequest(plugin.kind, prompt)
            val confirm = Lexicons.defaults.text(LexKeys.DECISION_CONFIRM)
            var registry = SaveableStateRegistry(null) { true }
            val content = @Composable {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    plugin.Surface(request, host)
                }
            }
            lateinit var saved: Map<String, List<Any?>>
            spokenScreen(content) {
                check(nodes().none { it.label == confirm })
                custom(place.label)
                check(nodes().single { it.label == confirm }.clickable)
                saved = registry.performSave()
            }
            registry = SaveableStateRegistry(saved) { true }
            spokenScreen(content) {
                check(nodes().single { it.label == confirm }.clickable)
                check(host.sent.isEmpty() && phone.state.committedInputs == before.committedInputs)
                pick(confirm)
                val target = host.sent.single() as Target.Hotspot
                check(target.asset.value == source && target.region == place.id)
                check(nodes().none { it.label == confirm })
            }
        }
    }

    @Test
    fun aRestoredPickMustStillBeAllowedForThisPlaybackAndQuestion() {
        ToolSession(::comparisonFixture).use { phone ->
            val before = phone.state
            val view = checkNotNull(before.argumentView(checkNotNull(before.interaction)))
            val key = before.comparisonKey(phone.index, view)
            val left = pin("P01")
            val right = pin("P02")
            val offered = listOf(left, right)
            val old = selection(offered)
            check(old.picker.pick(right))
            val saved = with(old.pickSaver(key)) { checkNotNull(SaverScope { true }.save(old)) }
            val next = selection(offered)
            check(
                next
                    .pickSaver(key)
                    .restore(saved)
                    ?.picker
                    ?.selected
                    ?.item == right,
            )
            check(!next.picker.confirm(checkNotNull(old.picker.selected)) { error("Stale pick") })
            check(selection(listOf(left)).pickSaver(key).restore(saved) == null)
            // Every sitting counts from nought how often the story began. That a new beginning finds nothing is ToolMemory's work.
            val again = before.copy(playback = before.playback.inc()).comparisonKey(phone.index, view)
            check(again == key) { "In the next sitting his table is empty" }
            val question = before.comparisonKey(phone.index.inc(), view)
            check(selection(offered).pickSaver(question).restore(saved) == null)
        }
    }

    private fun firstPlace(view: ArgumentView): Pair<String, Place> {
        val source =
            view.fields
                .getValue("tapOn")
                .jsonPrimitive.content
        val place =
            view.images
                .getValue(source)
                .places()
                .first()
        return source to place
    }

    private fun selection(rows: List<ComparisonItem>) = ComparisonSelection(rows, "pin(P01)", setOf("pin"))

    private fun pin(id: String) = ComparisonItem(Target.Pin(PinId(id)), "pin", id, "")

    private companion object {
        const val WIDTH = 120
        const val HEIGHT = 90
    }
}

package studio.surfaces

import android.content.pm.ApplicationInfo
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.query.ArgumentView
import studio.engine.query.ComparisonFeedback
import studio.engine.query.argumentView
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.compare.places
import studio.surfaces.compare.reviewImage
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ComparePlaceholderUiTest {
    @Test
    fun onlyDebugDevelopmentExposesTheReviewActionsAndDrawsTheContours() {
        reviewBuild(debug = true) { exercise(release = false, review = true) }
    }

    @Test
    fun nonDebugDevelopmentUsesRealAnswerRowsWithoutHotspotActions() {
        reviewBuild(debug = false) { exercise(release = false, review = false) }
    }

    @Test
    fun evenADebugPhoneCannotShowAReleasePacksRegionLabels() {
        reviewBuild(debug = true) { exercise(release = true, review = false) }
    }

    @Test
    fun noEarlyLabelsForRealArtOrADebuggableBuild() {
        ToolSession(::comparisonFixture).use { phone ->
            check(ComparisonFeedback.unavailableArt(phone.session, true) == null)
            val hidden = checkNotNull(ComparisonFeedback.unavailableArt(phone.session, false))
            check(hidden.options(phone.state).isEmpty())
        }
    }

    private fun exercise(
        release: Boolean,
        review: Boolean,
    ) {
        ToolSession { placeholders(it, release) }.use { phone ->
            val before = phone.state
            val prompt = checkNotNull(before.interaction)
            val view = checkNotNull(before.argumentView(prompt))
            check(view.placeholders && view.development != release)
            val first = phone.choice.options.first()
            val target = first.targets.single() as Target.Hotspot
            val tools = SearchFeedback(phone.session).choices
            val card = sessionCard(phone.session, emptySet(), tools)
            val plugin = ComparePlugin(phone.session, card, tools) { error("Unexpected image decoding") }
            val host = Selection(phone.index)
            val request = SurfaceRequest(plugin.kind, prompt)
            spokenScreen({ plugin.Surface(request, host) }) {
                pickInitial(view, target, first.label, review)
                check(phone.state.committedInputs == before.committedInputs)
                if (host.pending == null) pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
            }
            val input = checkNotNull(host.pending)
            val expected =
                if (review || prompt.options.isEmpty()) {
                    Input.Submit(phone.index, target)
                } else {
                    Input.Choose(phone.index, FIRST)
                }
            check(input == expected)
            phone.play(input)
            val retired = checkNotNull(ComparisonFeedback.unavailableArt(phone.session, false))
            check(retired.options(before).isEmpty())
        }
    }

    private fun SpokenScreen.pickInitial(
        view: ArgumentView,
        target: Target.Hotspot,
        answer: String,
        review: Boolean,
    ) {
        val layer =
            view.fields
                .getValue("tapOn")
                .jsonPrimitive.content
        val art = view.images.getValue(layer)
        val places = art.places()
        val names = places.map { it.label }
        check(names.isNotEmpty())
        val actions = nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        if (!review) {
            check(actions.none { it.label in names })
            pick(answer)
            return
        }
        val blank = reviewImage(layer, emptyList()).asAndroidBitmap()
        check(!blank.sameAs(reviewImage(layer, places).asAndroidBitmap()))
        check(names.all { label -> actions.any { it.label == label } })
        custom(places.single { it.id == target.region }.label)
    }

    private fun placeholders(
        pack: EpisodePack,
        release: Boolean,
    ): EpisodePack = comparisonFixture(pack).withAssets(release, emptyList()).withHashes()

    private fun reviewBuild(
        debug: Boolean,
        play: () -> Unit,
    ) {
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val previous = info.flags
        val flag = ApplicationInfo.FLAG_DEBUGGABLE
        try {
            info.flags = if (debug) previous or flag else previous and flag.inv()
            play()
        } finally {
            info.flags = previous
        }
    }

    private class Selection(
        private val index: Int,
    ) : SurfaceHost<Target> {
        var pending: Input? = null
            private set

        override fun submit(target: Target) {
            check(pending == null)
            pending = Input.Submit(index, target)
        }

        override fun choose(optionIndex: Int) {
            check(pending == null)
            pending = Input.Choose(index, optionIndex)
        }

        override fun dismiss() = error("Unexpected dismissal")
    }

    private companion object {
        const val FIRST = 0
    }
}

package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import studio.engine.query.argumentView
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.compare.label
import studio.surfaces.compare.places
import studio.surfaces.cross.CrossPlugin
import studio.surfaces.search.SearchFeedback
import studio.surfaces.tool.MountedTool
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

private const val WIDTH = 120
private const val HEIGHT = 90
private const val ONE_MISS = 1
private val confirm = Lexicons.defaults.text(LexKeys.DECISION_CONFIRM)

internal fun ToolSession.selectSpot(target: Target.Hotspot): Input.Submit {
    val prompt = checkNotNull(state.interaction)
    val view = checkNotNull(state.argumentView(prompt))
    val layer = view.fields.label("tapOn")
    val places = view.images.getValue(layer).places()
    val place = places.single { it.id == target.region }
    val tools = SearchFeedback(session).choices
    val plugin = ComparePlugin(session, SpokenTarget(), tools) { remember(it) { ImageBitmap(WIDTH, HEIGHT) } }
    val mounted = MiniControls(this)
    val host =
        mounted.open { answer ->
            answer is Target.Hotspot && answer.asset.value == layer && places.any { it.id == answer.region }
        }
    withReviewBuild {
        mounted.show(plugin, host) {
            custom(Lexicons.defaults.text(LexKeys.COMPARE_ELSEWHERE))
            pick(confirm)
            mounted.unchanged()
            check(tools.statistics(state)[prompt.index] == ONE_MISS)
            custom(place.label)
            mounted.unchanged()
            mounted.commit(target) { pick(confirm) }
        }
    }
    return mounted.submitted()
}

internal fun ToolSession.attachClaim(
    target: Target.Against,
    miss: Target?,
): Input.Submit {
    val prompt = checkNotNull(state.interaction)
    val view = checkNotNull(session.argumentView(state, prompt))
    val claims =
        view.fields
            .getValue("claim")
            .jsonArray
            .map { it.jsonObject.label("id") }
    val visible = view.evidence.toMap()
    val mounted = MiniControls(this)
    val host =
        mounted.open { answer ->
            answer is Target.Against && answer.claim.value in claims && answer.target.items().all { it in visible }
        }
    mounted.show(CrossPlugin(session, SpokenTarget()), host) {
        val cards = nodes().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton }
        check(cards.size == claims.size)
        cards[claims.indexOf(target.claim.value)].activate()
        val selection = target.target
        completeSlots(mounted, visible, selection, miss)
        // An open tail belongs to the writer's matcher. A player always sends the concrete items.
        val answer = if (selection is Target.Sequence) Target.Sequence(selection.items) else selection
        mounted.commit(Target.Against(target.claim, answer)) { pick(confirm) }
    }
    return mounted.submitted()
}

private fun SpokenScreen.completeSlots(
    mounted: MiniControls,
    visible: Map<Target, String>,
    selection: Target,
    miss: Target?,
) {
    val incomplete = nodes().single { it.label == confirm }
    check(incomplete.config.contains(SemanticsProperties.Disabled))
    if (incomplete.clickable) incomplete.activate()
    mounted.unchanged()
    val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
    if (miss != null) {
        nodes().first { it.clickable && attach in it.label }.activate()
        val wrong = visible.getValue(miss)
        pick(wrong)
        pick(confirm)
        mounted.checkMiss()
        nodes().first { it.clickable && wrong in it.label }.activate()
        pick(visible.getValue(selection))
        mounted.unchanged()
    } else {
        for (item in selection.items()) {
            nodes().first { it.clickable && attach in it.label }.activate()
            pick(visible.getValue(item))
            mounted.unchanged()
        }
    }
}

private fun Target.items(): List<Target> = (this as? Target.Sequence)?.items ?: listOf(this)

private class MiniControls(
    private val phone: ToolSession,
) {
    private val inputs = mutableListOf<Input>()
    private val before = phone.state.committedInputs
    private val prompt = checkNotNull(phone.state.interaction)
    private val feedback = SearchFeedback(phone.session).choices

    fun open(allow: (Target) -> Boolean): SurfaceHost<Target> {
        val mounted =
            checkNotNull(
                MountedTool.open(phone.session, phone.time.scope) { input, accepted ->
                    check(accepted)
                    inputs.add(input)
                },
            )
        mounted.start()
        return checkNotNull(mounted.present(allow))
    }

    fun show(
        plugin: SurfacePlugin,
        host: SurfaceHost<Target>,
        exercise: SpokenScreen.() -> Unit,
    ) {
        val request = SurfaceRequest(plugin.kind, prompt)
        spokenScreen({
            CompositionLocalProvider(LocalAnswerMiss provides feedback::missed) { plugin.Surface(request, host) }
        }, exercise)
    }

    fun unchanged() {
        phone.time.advanceUntilIdle()
        phone.verify()
        check(inputs.isEmpty() && phone.state.committedInputs == before)
    }

    fun checkMiss() {
        unchanged()
        check(feedback.statistics(phone.state) == mapOf(prompt.index to ONE_MISS))
    }

    fun commit(
        expected: Target,
        press: () -> Unit,
    ) {
        val input = Input.Submit(prompt.index, expected)
        phone.play(input, press)
        check(inputs.single() == input)
    }

    fun submitted(): Input.Submit = inputs.single() as Input.Submit
}

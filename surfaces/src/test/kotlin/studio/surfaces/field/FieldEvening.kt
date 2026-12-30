package studio.surfaces.field

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Field
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.scene.FloorPlan
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.Order
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.ToolStorage
import studio.surfaces.spokenScreen
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** An evening with one question that plays [scene]. Each of the [orders] is the answer of one option. */
internal fun fieldEvening(
    scene: FieldScene?,
    vararg orders: Order,
): (EpisodePack) -> EpisodePack =
    { pack ->
        val options = orders.mapIndexed { index, order -> OptionDef("Road $index", targets = listOf(order.target())) }
        val question = InteractionDef(Presentation.TOOL, Field.KIND, Resolution.COMMIT, "Now?", null, options)
        val table = scene?.let { FieldTable.TABLE.encode(FieldTable(mapOf(QUESTION to it))) }
        EpisodePack(
            pack.header,
            listOf(Op.Ask(QUESTION), Op.Lock("End", true)),
            listOf(question),
            tables = table?.let { mapOf(Field.KIND to it) }.orEmpty(),
        ).withHashes()
    }

/** The scenes on a real session. With the same [storage] the next one is the phone after a new start. */
internal fun ((EpisodePack) -> EpisodePack).play(
    storage: ToolStorage = ToolStorage(),
    play: SpokenScreen.(FieldPhone) -> Unit,
) = ToolSession(this, storage).use { run ->
    val phone = FieldPhone(run)
    spokenScreen({ fieldDesk { phone.page() } }) { play(phone) }
}

/** Shows the question while it is open, and passes an answer on unless it is busy. */
internal class FieldPhone(
    val run: ToolSession,
) : SurfaceHost<Target> {
    val sent = mutableListOf<Target>()
    var busy = false
    var open by mutableStateOf(true)
    private val request = SurfaceRequest(Field.KIND, checkNotNull(run.state.interaction))
    private val plugin = fieldSurface(run.session, FieldMemory(), Card, ::plan, { null })

    @Composable
    fun page() {
        if (open) plugin.Surface(request, this)
    }

    /** The session takes what the page has told it, and the page sees that. */
    fun settle(screen: SpokenScreen) {
        repeat(ROUNDS) {
            screen.nodes()
            run.time.advanceUntilIdle()
        }
        screen.nodes()
    }

    override fun submit(target: Target) {
        sent.add(target)
        if (!busy) run.play(Input.Submit(request.interaction.index, target))
    }

    override fun choose(optionIndex: Int) = error("A scene has no list of options")

    override fun dismiss() = Unit

    private fun plan(id: String): FloorPlan? = HouseSample.plan.takeIf { it.id == id }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(CARD)
    }

    companion object {
        const val CARD = "The card"
        private const val ROUNDS = 2
    }
}

private const val QUESTION = 0

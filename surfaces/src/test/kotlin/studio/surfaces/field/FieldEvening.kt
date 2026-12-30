package studio.surfaces.field

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import studio.engine.director.TimePolicy
import studio.engine.query.Field
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.Words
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
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.ToolStorage
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory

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
            direction = table?.let { mapOf(Field.KIND to it) }.orEmpty(),
        ).withHashes()
    }

/** The scenes on a real session. With the same [storage] the next one is the phone after a new start. */
internal fun ((EpisodePack) -> EpisodePack).play(
    storage: ToolStorage = ToolStorage(),
    time: TimePolicy = TimePolicy.Standard,
    play: SpokenScreen.(FieldPhone) -> Unit,
) = ToolSession(this, storage).use { run ->
    val phone = FieldPhone(run, time)
    spokenScreen({ fieldDesk { phone.page() } }) { play(phone) }
}

/** Shows the question while it is open, and passes an answer on unless it is busy. */
internal class FieldPhone(
    val run: ToolSession,
    time: TimePolicy,
) : SurfaceHost<Target> {
    val sent = mutableListOf<Target>()
    var busy = false

    /** The voices it was asked for, and how long each of them speaks. Without sound that is no time at all. */
    val voices = mutableListOf<String>()
    var voiceMs = SILENT
    var open by mutableStateOf(true)
    private val request = SurfaceRequest(Field.KIND, checkNotNull(run.state.interaction))
    private val media = FieldMedia(::plan, GateSample.stills) { ::speak }
    private val plugin = fieldSurface(run.session, Card, media) { time }

    /** The memory of the phone stands above the page, as in the app. */
    private val memory = ToolMemory()

    @Composable
    fun page() =
        CompositionLocalProvider(LocalToolMemory provides memory) {
            if (open) memory.Page(run.state, "question") { plugin.Surface(request, this) }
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

    private suspend fun speak(voice: AssetId) {
        voices += voice.value
        if (voiceMs > SILENT) stay(voiceMs)
    }

    private fun plan(id: String): FloorPlan? = listOf(HouseSample.plan, StreetSample.plan).find { it.id == id }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(CARD)
    }

    /** He sends each unit to its door and says yes when he is asked once more. */
    fun send(
        screen: SpokenScreen,
        order: Order,
    ) = with(screen) {
        for (move in order.moves) {
            // A mark on the plan, or a card that says more than its name.
            for (name in listOf(HouseSample.unit(move.what).sign, HouseSample.brief.doors.getValue(move.at))) {
                nodes().first { it.clickable && name in it.label.split(", ") }.activate()
            }
        }
        pick(words.text(P65Words.ORDER))
        pick(words.text(P65Words.SEND))
        settle(this)
    }

    companion object {
        private val words = Words.of("en")
        const val CARD = "The card"
        private const val ROUNDS = 2
        private const val SILENT = 0L
    }
}

/** The two switches of the form stand on every page. */
internal val SemanticsNode.choosesForm: Boolean get() = label in forms

private val forms = listOf(P65Words.SLOW, P65Words.TEXT).map { Words.of("en").text(it) }
private const val QUESTION = 0

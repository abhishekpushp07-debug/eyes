package studio.engine.field

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.EngineFixture
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall

internal fun orderOf(vararg moves: Pair<String, String>): Order =
    Order(moves.map { (at, what) -> Order.Move(at, what) })

/** The frame after he has given [order], or this one if that cannot be. */
internal fun SessionState.giving(order: Order): SessionState =
    copy(viewState = withOrder(Intent.KeepOrder(playback, order, given = true)))

/** One question of one evening that plays [scene]. The options stand in the order of [orders]. */
internal fun fieldFixture(
    scene: FieldScene,
    orders: List<Order>,
    vararg fields: Pair<String, JsonElement>,
): EngineFixture {
    val (title, pack) = sample()
    val thread = title.cast.threads.first()
    val options = orders.mapIndexed { index, order -> OptionDef("Road $index", targets = listOf(order.target())) }
    val question = InteractionDef(Presentation.TOOL, "field", Resolution.COMMIT, "Now?", null, options)
    val before = listOf(Op.Enter(OpContext.InThread(thread.id)), Op.Say(thread.members.last(), Body.Text("Ready.")))
    val evening =
        EpisodePack(
            pack.header,
            before + Op.Ask(FieldSamples.QUESTION) + Op.Lock("End", true),
            listOf(question),
            direction =
                mapOf(
                    "choice.${before.size}" to JsonObject(mapOf(*fields)),
                    "field" to FieldTable.TABLE.encode(FieldTable(mapOf(FieldSamples.QUESTION to scene))),
                ),
        )
    return title to evening.withHashes()
}

/** The same evening without its scene. */
internal fun EngineFixture.sceneless(): EngineFixture {
    val kept = second.direction.filterKeys { it != FieldTable.TABLE.name }
    return first to EpisodePack(second.header, second.ops, second.interactions, direction = kept).withHashes()
}

/** The same evening with other options, each with all orders it is written with. */
internal fun EngineFixture.answering(vararg options: List<Order>): EngineFixture {
    val old = second.interactions.single()
    val roads = options.mapIndexed { index, orders -> OptionDef("Road $index", targets = orders.map { it.target() }) }
    val question = InteractionDef(old.present, old.tool, old.resolve, old.prompt, old.anchor, roads)
    val evening = EpisodePack(second.header, second.ops, listOf(question), direction = second.direction)
    return first to evening.withHashes()
}

internal object FieldSamples {
    const val QUESTION = 0
    private const val ONE = 1
    private const val TWO = 2
    private const val THREE = 3
    private const val FIRST_FRAME = 10
    private const val LAST_FRAME = 14
    private const val FACE = 40

    private val doors = mapOf("gate" to "Gate", "yard" to "Yard door", "roof" to "Roof")
    private val near = doors.mapValues { ONE }

    /** One man through one door. Units one and three count one, unit two counts two. Three stop him clean. */
    val raid =
        FieldScene(
            FieldBrief.Raid(
                "shed",
                doors,
                listOf(
                    FieldBrief.Unit("one", "Unit 1", ONE, near),
                    FieldBrief.Unit("two", "Unit 2", TWO, near),
                    FieldBrief.Unit("three", "Unit 3", ONE, near),
                ),
            ),
            FieldTruth.Raid(listOf(FieldTruth.Runner("the man inside", TWO, listOf("gate"), THREE))),
            listOf(
                RadioCall("reached.gate", line = "At the gate."),
                RadioCall("held.gate", line = "Stop there!"),
                RadioCall("gone.gate", line = "He is out."),
                RadioCall("open.gate", "Desk", "The gate stands open."),
            ),
        )

    /** Lost, clean, costly. */
    val raidOrders = listOf(orderOf(), orderOf("gate" to "one", "gate" to "two"), orderOf("gate" to "three"))

    private val ways = mapOf("left" to "To the left", "right" to "To the right")

    /** Left through a crowd, then right through an empty street, then left again. One mistake of a kind is enough. */
    val walk =
        FieldScene(
            FieldBrief.Follow(
                "lane",
                listOf(
                    FieldBrief.Corner("shop", "He looks at the shoes.", ways),
                    FieldBrief.Corner("bridge", "He lights a lamp.", ways),
                    FieldBrief.Corner("well", "He counts his money.", ways),
                ),
            ),
            FieldTruth.Follow(
                listOf(
                    FieldTruth.Turn("left", crowded = true),
                    FieldTruth.Turn("right", crowded = false, eyes = "the seller"),
                    FieldTruth.Turn("left", crowded = false, eyes = "the porter"),
                ),
                sight = ONE,
                patience = ONE,
            ),
            listOf(RadioCall("noticed.the seller", "Desk", "Somebody waved at him.")),
        )

    val walkOrders =
        listOf(
            orderOf("shop" to "left.near", "bridge" to "right.far", "well" to "left.far"),
            orderOf("shop" to "left.near", "bridge" to "right.near", "well" to "left.far"),
            orderOf("shop" to "right.near"),
        )

    val watch =
        FieldScene(
            FieldBrief.Watch(AssetId("gate-view"), TWO, listOf(FieldBrief.Sight(FIRST_FRAME, "A van stops."))),
            FieldTruth.Watch(
                listOf(
                    FieldTruth.Window(FIRST_FRAME, LAST_FRAME, Degree.COSTLY),
                    FieldTruth.Window(FACE, FACE, Degree.CLEAN),
                ),
            ),
            listOf(RadioCall("kept.gate-view", "Desk", "Got it.")),
        )

    val watchOrders =
        listOf(orderOf("gate-view" to "$FACE"), orderOf(), orderOf("gate-view" to "$FIRST_FRAME"))

    fun silence(option: Int): Array<Pair<String, JsonElement>> =
        arrayOf("deadline" to JsonPrimitive(ONE), "onTimeout" to JsonPrimitive(option))
}

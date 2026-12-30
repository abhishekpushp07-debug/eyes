package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A question for one tool, a chat, two pins in his hand, and three papers of which one is not open yet. */
internal abstract class ToolOptionsRig {
    protected val fixture = sample()
    protected val thread =
        fixture.first.cast.threads
            .first()
    protected val chat = OpContext.InThread(thread.id)
    protected val ticket = PinId("ticket")
    protected val map = PinId("map")
    protected val held = listOf(ticket, map)
    protected val files =
        fixture.second.header.run {
            val gates = listOf(FileVisibility.Always, FileVisibility.Granted(PinId("later"), season))
            val rows =
                gates.mapIndexed { index, gate ->
                    val paper = FileContent.Document("paper$index", FileOrigin(season, episode), SECOND)
                    FileDef(AssetId("paper$index"), FileDetails("box", "Paper", date), paper, gate)
                }
            val log = FileContent.Log("gate", FileOrigin(season, episode))
            val register = FileDef(AssetId("gate"), FileDetails("box", "Gate", date), log, FileVisibility.Always)
            FileDirectory(listOf(FileFolder("box", "Box")), rows + register)
        }
    protected val papers =
        List(LIMIT) { "paper$it" }.associate { name ->
            "doc.$name" to buildJsonObject { putJsonArray("pages") { add(JsonPrimitive("One line")) } }
        } + ("log.gate" to register("08:00", "09:00"))

    private fun register(vararg hours: String): JsonObject =
        buildJsonObject {
            put("id", "gate")
            putJsonArray("rows") {
                for (hour in hours) {
                    addJsonObject {
                        put("time", hour)
                        put("text", "A row")
                    }
                }
            }
        }

    protected fun option(
        label: String,
        target: Target,
    ) = OptionDef(label, targets = listOf(target))

    protected fun open(
        tool: String,
        options: List<OptionDef>,
        fields: JsonObject,
        lines: List<Body> = listOf(Body.Text("Platform ticket")),
    ): SessionClock {
        val title = fixture.first.copy(files = files)
        val me =
            title.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        val sender = thread.members.first { it != me }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, options)
        val before =
            listOf(Op.Enter(chat)) + lines.map { Op.Say(sender, it) } +
                held.map { Op.Grant(it, GrantMode.AUTO) }
        val episode =
            EpisodePack(
                fixture.second.header,
                before + Op.Ask(FIRST) + Op.Lock("End", true),
                listOf(question),
                pins = (held + PinId("later")).map { PinDef(it, it.value, "") },
                direction = papers + ("choice.${before.size}" to fields),
            )
        return (title to episode).sessionClock().also { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertEquals(tool, assertNotNull(time.director.state.value.interaction).tool)
        }
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val LIMIT = 2
    }
}

package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.assertNotNull

/** One evening in one chat: some papers, one case, and a line behind it. */
internal class CaseFixture(
    private val options: List<OptionDef>,
    private val claims: Map<String, String> = emptyMap(),
    private val resolve: Resolution = Resolution.RETRY,
    private val thread: ThreadId = ThreadId("nell"),
) {
    private val title = sample().first
    private val header = sample().second.header
    private val chat = OpContext.InThread(thread)

    val pack: EpisodePack
        get() {
            val before =
                listOf(Op.Enter(chat)) + WORDS.map { Op.Say(ContactId("nell"), Body.Text(it)) } +
                    PAPERS.map { Op.Grant(it.id, GrantMode.AUTO) } + Op.Say(ContactId("nell"), Body.Text("Well?"))
            val question = InteractionDef(Presentation.TOOL, Cases.KIND, resolve, "So he came back.", null, options)
            // An open question that does not hold the story back needs something else that does.
            val own =
                if (resolve ==
                    Resolution.OPTIONAL
                ) {
                    listOf(Op.Say(ContactId("ash"), Body.Text("Wait.")))
                } else {
                    emptyList()
                }
            val later = own + Op.Say(ContactId("nell"), Body.Text(LATER))
            return EpisodePack(
                header,
                before + Op.Ask(FIRST) + later + Op.Lock("End", true),
                listOf(question),
                pins = (PAPERS + UNSEEN).map { PinDef(it.id, "Paper ${it.id.value}", "") },
                direction = mapOf("choice.${before.size}" to JsonObject(fields())),
            )
        }

    private fun fields(): Map<String, JsonElement> {
        if (claims.isEmpty()) return emptyMap()
        val entries =
            claims.map { (id, words) ->
                JsonObject(mapOf("id" to JsonPrimitive(id), "from" to JsonPrimitive("text(\"$words\")")))
            }
        return mapOf("claim" to JsonArray(entries))
    }

    fun open(): SessionClock =
        (title to pack).sessionClock().also { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertNotNull(time.director.state.value.interaction)
        }

    companion object {
        const val FIRST = 0
        const val ANY = 1
        const val LATER = "Then I know enough."
        private const val SOLD = "The kiosk sold it at nine"
        private const val NOBODY = "Nobody was at the counter"
        private val WORDS = listOf(SOLD, NOBODY)
        private val NAMES = listOf("KEY", "SPARE", "RECEIPT", "BILL", "PHOTO")
        val PAPERS = NAMES.map { Target.Pin(PinId(it)) }
        val UNSEEN = Target.Pin(PinId("LETTER"))
        val KEY = PAPERS[NAMES.indexOf("KEY")]
        val SPARE = PAPERS[NAMES.indexOf("SPARE")]
        val RECEIPT = PAPERS[NAMES.indexOf("RECEIPT")]
        val BILL = PAPERS[NAMES.indexOf("BILL")]
        val PHOTO = PAPERS[NAMES.indexOf("PHOTO")]
        val LINE = Target.Message(ThreadId("nell"), SOLD)
        val OTHER_LINE = Target.Message(ThreadId("nell"), NOBODY)

        /** One of these papers holds the ground. */
        fun leg(vararg papers: Target): SetOf = SetOf(papers.toSet(), enough = ANY)

        fun option(
            label: String,
            target: Target,
            result: ChoiceResult = ChoiceResult.RIGHT,
        ) = OptionDef(label, result = result, targets = listOf(target))

        fun said(
            claim: String,
            grounds: Grounds,
        ) = Target.Against(ClaimId(claim), grounds)
    }
}

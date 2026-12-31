package studio.app.walk

import kotlinx.serialization.json.JsonObject
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable

/**
 * The practice title of the phone in a bag, and it rings. After the question about the van somebody calls the strange phone,
 * then the story asks once more on it. When it is back in its bag, his own phone rings.
 */
internal class RungPacks(
    private val packs: PackSource,
) : PackSource by packs {
    override suspend fun title(id: TitleId) = packs.title(id).map { it.rung() }

    override suspend fun episode(key: EpisodeKey) = packs.episode(key).map { it.rung() }

    companion object {
        const val ONCE_MORE = "FIND · And where was it later?"
        const val THERE = "Kit? The van is not in the yard."
        const val HERE = "Bring the list with you when you come."
        val rosa = Line("found", "rosa", "Rosa")
        val nell = Line("mine", "nell", "Nell")
        private const val FIRST = 1

        /** The rows of the episode: the question about the van, the bag that goes back, and the first word after it. */
        private const val FOUND = 27
        private const val BACK = 34
        private const val TOLD = 38

        fun TitlePack.rung(): TitlePack {
            val phones = checkNotNull(PhonesTable.TABLE.of(this)).devices
            val lines = listOf(rosa, nell)
            val told =
                PhonesTable(
                    phones.map { phone ->
                        phone.copy(threads = phone.threads + lines.filter { it.phone == phone.id.value }.map { it.id })
                    },
                )
            return copy(
                cast = Cast(cast.contacts, cast.threads + lines.map { it.thread }),
                tables = tables + (PhonesTable.TABLE.run { name to encode(told) }),
            )
        }

        fun EpisodePack.rung(): EpisodePack {
            if (header.episode != FIRST) return this
            val later =
                interactions[(ops[FOUND] as Op.Ask).interaction].run {
                    InteractionDef(present, tool, resolve, ONCE_MORE, anchor, options, closesAt)
                }
            val first = ops.take(FOUND.inc()) + rosa.rings(THERE) + ops[FOUND.dec()]
            val back = ops.subList(BACK, TOLD)
            val home = back.filterIsInstance<Op.Enter>().last()
            val all = first + Op.Ask(interactions.size) + back + nell.rings(HERE) + home + ops.last()
            val told = direction.filterKeys { (it.substringAfterLast('.').toIntOrNull() ?: FIRST) <= FOUND }
            val again: Map<String, JsonObject> = mapOf("choice.${first.size}" to direction.getValue("choice.$FOUND"))
            return EpisodePack(
                header,
                all,
                interactions + later,
                pages,
                pins,
                places,
                assets,
                told + again,
                infoPages,
                tables = tables,
            )
        }
    }

    class Line(
        val phone: String,
        private val who: String,
        private val name: String,
    ) {
        val id = ThreadId("$phone-call-$who")
        val thread get() = ThreadDef(id, "CALL · $name", ThreadKind.CALL, name, AppId("chat"), listOf(ContactId(who)))

        fun rings(words: String): List<Op> =
            listOf(
                Op.Enter(OpContext.InThread(ThreadId("$phone-$who"))),
                Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to name))),
                Op.Enter(OpContext.InThread(id)),
                Op.Say(ContactId(who), Body.Text(words)),
                Op.Say(ContactId(who), Body.Text("Are you there?")),
                Op.Sys(SysEvent("call.ended", mapOf("who" to name, "dur" to "0 min 40 sec"))),
            )
    }
}

@file:Suppress("MagicNumber") // The numbers are those of the story, its papers and its evenings.

package studio.app.book3

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import studio.app.InterruptionApp
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents

/** "The Grey Parcel", bound by another writer. Every operation keeps its place, so its papers stay with their questions. */
internal class Rebound(
    private val packs: PackSource,
    private val cover: (TitlePack) -> TitlePack = { it },
    private val change: (EpisodePack) -> EpisodePack,
) : PackSource by packs {
    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        packs.title(id).map { if (id == PARCEL) cover(it) else it }

    /** A second evening that only a test knows is made of the first. */
    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        if (key.title != PARCEL) return packs.episode(key)
        return packs.episode(key.copy(episode = 1)).map { change(it.of(key.episode)) }
    }

    companion object {
        val PARCEL = TitleId("p59")
        const val ASK = 5
        val KIT = PhoneId("kit")
        val PIP = PhoneId("pip")
        private val wren = ContactId("wren")
        private val pip = ContactId("pip")
        private val hers = ThreadId("kit-pip")

        private fun wren(words: String): Op = Op.Say(wren, Body.Text(words))

        /** What follows the first question gives way to [lines]. */
        fun EpisodePack.after(
            first: Resolution,
            lines: List<Op> = emptyList(),
            more: Map<String, JsonObject> = emptyMap(),
        ): EpisodePack {
            val asked =
                interactions.mapIndexed { index, one ->
                    if (index > 0) return@mapIndexed one
                    one.run { InteractionDef(present, tool, first, prompt, anchor, options, closesAt) }
                }
            val rest = ops.take(ASK + 1) + lines + ops.drop(ASK + 1 + lines.size)
            return EpisodePack(header, rest, asked, pages, pins, places, assets, direction, infoPages, tables + more)
        }

        private fun EpisodePack.of(evening: Int) =
            EpisodePack(
                header.copy(episode = evening),
                ops,
                interactions,
                pages,
                pins,
                places,
                assets,
                direction,
                infoPages,
                tables,
            )

        /** Two lines on the first evening, and all the papers on the second. */
        fun shortFirst(pack: EpisodePack): EpisodePack {
            if (pack.header.episode > 1) return pack
            return pack.run {
                EpisodePack(
                    header,
                    ops.take(ASK) + ops.takeLast(2),
                    emptyList(),
                    pages,
                    pins,
                    places,
                    assets,
                )
            }
        }

        fun twoEvenings(title: TitlePack): TitlePack {
            val form = TitleManifest.serializer()
            val whole = Json.encodeToJsonElement(form, title.manifest).jsonObject
            val season =
                whole
                    .getValue("seasons")
                    .jsonArray
                    .single()
                    .jsonObject
            val first =
                season
                    .getValue("episodes")
                    .jsonArray
                    .single()
                    .jsonObject
            val second = JsonObject(first + mapOf("id" to JsonPrimitive("e2"), "number" to JsonPrimitive(2)))
            val both = JsonObject(season + ("episodes" to JsonArray(listOf(first, second))))
            val manifest = JsonObject(whole + ("seasons" to JsonArray(listOf(both))))
            // The library counts the evenings in a list of its own, and a real title has the same ones in both.
            return Json.decodeFromJsonElement(form, manifest).let {
                title.copy(manifest = it, catalog = CatalogEntry.from(it))
            }
        }

        /** After the first question he holds her phone, writes one line as she, and gets his own back. */
        fun handedOver(pack: EpisodePack): EpisodePack {
            val lines =
                listOf(
                    hand(KIT, wren),
                    Op.Enter(OpContext.InThread(hers)),
                    wren("He takes long."),
                    hand(PIP, pip),
                    Op.Enter(OpContext.InThread(ThreadId("wren"))),
                    wren("There you are."),
                )
            val begins = PhoneTurns.TABLE.run { mapOf(name to encode(PhoneTurns(PIP, pip))) }
            return pack.after(Resolution.COMMIT, lines, begins)
        }

        fun twoPhones(title: TitlePack): TitlePack {
            val chat = ThreadDef(hers, "Pip", ThreadKind.CHAT, "Pip", AppId("chat"), listOf(pip, wren))
            val phones =
                listOf(Device(PIP, pip, title.cast.threads.map { it.id }), Device(KIT, wren, listOf(hers)))
            return title.copy(
                cast = Cast(title.cast.contacts, title.cast.threads + chat),
                tables = title.tables + PhonesTable.TABLE.run { name to encode(PhonesTable(phones)) },
            )
        }

        private fun hand(
            phone: PhoneId,
            holder: ContactId,
        ): Op = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone.value, "holder" to holder.value)))
    }
}

/** A wrong answer may be tried again: this is what a tool question is when its writer says nothing about it. */
internal class AgainApp : InterruptionApp() {
    override fun source(): PackSource = with(Rebound) { Rebound(super.source()) { it.after(Resolution.RETRY) } }
}

/** Between two questions he holds the phone of Wren. */
internal class TwoPhonesApp : InterruptionApp() {
    override fun source(): PackSource = with(Rebound) { Rebound(super.source(), { twoPhones(it) }) { handedOver(it) } }
}

/** The story has two evenings, and the papers come on the second. */
internal class SecondEveningApp : InterruptionApp() {
    override fun source(): PackSource =
        with(Rebound) { Rebound(super.source(), { twoEvenings(it) }) { shortFirst(it) } }
}

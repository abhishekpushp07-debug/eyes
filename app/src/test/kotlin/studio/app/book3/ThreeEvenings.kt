@file:Suppress("MagicNumber") // Evenings, and the place of one operation in them.

package studio.app.book3

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import studio.app.InterruptionApp
import studio.app.TestPacks
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents

private val lastWord = TitleId("p70")
private const val THIRD = 3

/** "The Last Word" without its `files.toml`, and with a third evening that only a test knows: the second once more. */
internal class ThreeEvenings(
    private val packs: PackSource,
) : PackSource by packs {
    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        packs.title(id).map { it.copy(manifest = more(it), files = null) }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        if (key.episode < THIRD) return packs.episode(key)
        return packs.episode(key.copy(episode = THIRD - 1)).map { pack ->
            pack.run {
                EpisodePack(
                    header.copy(episode = THIRD),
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
            }
        }
    }

    private fun more(title: TitlePack): TitleManifest {
        val form = TitleManifest.serializer()
        val whole = Json.encodeToJsonElement(form, title.manifest).jsonObject
        val season =
            whole
                .getValue("seasons")
                .jsonArray
                .single()
                .jsonObject
        val evenings = season.getValue("episodes").jsonArray
        val third = evenings.last().jsonObject + mapOf("id" to JsonPrimitive("e3"), "number" to JsonPrimitive(THIRD))
        val longer = JsonObject(season + ("episodes" to JsonArray(evenings + JsonObject(third))))
        return Json.decodeFromJsonElement(form, JsonObject(whole + ("seasons" to JsonArray(listOf(longer)))))
    }
}

internal class ThreeEveningsApp : InterruptionApp() {
    override fun source(): PackSource = ThreeEvenings(TestPacks(listOf(lastWord)))
}

/** On his second evening somebody else's phone lies in his hand, from the first words on. */
internal class BorrowedPhoneApp : InterruptionApp() {
    override fun source(): PackSource = BorrowedPhone(TestPacks(listOf(lastWord)))
}

private class BorrowedPhone(
    private val packs: PackSource,
) : PackSource by packs {
    private val pell = ContactId("pell")
    private val bea = ContactId("bea")
    private val his = PhoneId("pell")
    private val hers = PhoneId("bea")

    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        packs.title(id).map { title ->
            val phones = PhonesTable(listOf(Device(his, pell, title.cast.threads.map { it.id }), Device(hers, bea)))
            title.copy(tables = title.tables + PhonesTable.TABLE.run { name to encode(phones) })
        }

    /** Every operation keeps its place: what the sergeant says first gives way to the hand that takes her phone. */
    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
        packs.episode(key).map { pack ->
            val taken = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to hers.value, "holder" to pell.value))
            val said = pack.ops.indexOfFirst { it is Op.Narrate }
            pack.run {
                EpisodePack(
                    header,
                    if (key.episode == 1) ops else ops.toMutableList().also { it[said] = Op.Sys(taken) },
                    interactions,
                    pages,
                    pins,
                    places,
                    assets,
                    direction,
                    infoPages,
                    tables + PhoneTurns.TABLE.run { name to encode(PhoneTurns(his, pell)) },
                )
            }
        }
}

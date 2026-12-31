package studio.engine.casefile

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.query.CaseFile
import studio.engine.session.History
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * On the first day he said a sentence and on the third he sealed one, and then an update gives both other words. Whatever a
 * later evening puts into his mouth has to be what he reads when he scrolls back to that day.
 */
internal class SameWordsTest {
    private val days = FourDays()
    private val season = days.play()
    private val corrected = FourDays.packs.map { it.corrected() }
    private val rebuilt = corrected.map { it.edition() }

    @Test
    fun whatHeSaidIsWhatHeReadsWhenHeScrollsBack() {
        val title = days.title
        val turned = rebuilt.map { pack -> pack.with(pack.interactions.map { it.with(it.options.reversed()) }) }
        val updates =
            mapOf(
                "only words" to (NEW to History(title) { corrected[it.episode.dec()] }),
                "another script, and his own is carried" to
                    (
                        OLD to
                            History(
                                title,
                                { key, _ -> FourDays.packs[key.episode.dec()] },
                            ) { rebuilt[it.episode.dec()] }
                    ),
                "another script, and his own is gone" to (NEW to History(title) { rebuilt[it.episode.dec()] }),
                "another script that he never played" to
                    (emptyList<String>() to History(title) { turned[it.episode.dec()] }),
            )
        for ((update, found) in updates) {
            val (expected, history) = found
            val file = history.said()
            val chat = history.chat()
            assertEquals(expected, file.sentences(), "$update: the case file")
            assertEquals(expected, chat.sentences(), "$update: the conversation")
            // He says a case with the sentence he laid on the table. The four days make it longer than what his chat keeps of it.
            val short = file.map { it.removeSuffix(FourDays.sentence("")) }
            assertTrue(chat.containsAll(short), "$update: ${short - chat.toSet()} stands in no conversation")
        }
    }

    private fun List<String>.sentences() = (OLD + NEW).filter { sentence -> any { sentence in it } }

    /** All that the case file says he said, in the envelopes too. */
    private fun History.said(): List<String> {
        val file = runBlocking { book(frame(), season.file.season) }.caseFile()
        val chosen = file.days.flatMap { it.moments }.filter { it.kind == CaseFile.MomentKind.DECIDED }
        return chosen.map { it.words } + file.scenes.mapNotNull { it.answer?.said } + file.sealed.mapNotNull { it.said }
    }

    /** What stands in his own conversations on his side. */
    private fun History.chat(): List<String> {
        val view = frame().view
        val me =
            title.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val rows = title.cast.threads.flatMap { runBlocking { thread(it.id, season.file.season, view) } }
        return rows.mapNotNull { row ->
            when (val item = row.item) {
                is Item.Bubble -> (item.body as? Body.Text)?.text.takeIf { item.from == me }
                is Item.PlayerAction -> item.label
                else -> null
            }
        }
    }

    private fun frame() = season.evenings.last().frame()

    private fun EpisodePack.corrected(): EpisodePack {
        fun String.corrected() = OLD.zip(NEW).fold(this) { text, (old, new) -> text.replace(old, new) }

        // What he says stands in the option and once more in what follows on it. The compiler writes both.
        fun Op.corrected(): Op {
            val words = ((this as? Op.Say)?.body as? Body.Text)?.text ?: return this
            return copy(body = Body.Text(words.corrected()))
        }

        fun OptionDef.corrected(): OptionDef {
            val after = outcome.map { it.corrected() }
            return OptionDef(label.corrected(), say?.corrected(), result, pins, targets, flags, meters, after, glyph)
        }

        val tables = direction.mapValues { (_, table) -> Json.parseToJsonElement("$table".corrected()).jsonObject }
        return with(interactions.map { it.corrected { option -> option.corrected() } }, tables)
    }

    private fun InteractionDef.corrected(change: (OptionDef) -> OptionDef) = with(options.map(change))

    private fun EpisodePack.edition(): EpisodePack {
        val now = header.copy(structureHash = "REBUILT")
        return EpisodePack(now, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
    }

    private companion object {
        val OLD = listOf("I will tell nobody that you asked.", "He took it for himself")
        val NEW = listOf("I shall not tell a soul.", "He wanted it for himself")
    }
}

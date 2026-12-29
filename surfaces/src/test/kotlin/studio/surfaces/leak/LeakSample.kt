package studio.surfaces.leak

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Ledgers
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon

internal val english = Words.of("en")

/** The words of the app, as a title brings them. */
@Composable
internal fun inEnglish(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStudioLexicon provides english, content = content)
}

/** One appointment in two or three wordings, and a stranger who knows one of them. */
@Suppress("MagicNumber") // Places and sizes of the sample.
internal class LeakSample(
    versions: Int = 2,
    people: Int = 0,
) {
    private val names = listOf("Tove", "Rask", "Brannigan-Featherstonehaugh")
    private val texts =
        listOf(
            "Nine sharp tomorrow, by the pump. Under the old lamp.",
            "Tomorrow by the pump, ten past nine. Behind the drying shed.",
            "Come tomorrow, not before half past nine and not after ten, by the pump, and if the lamp is out then go " +
                "round the back, where the ferryman keeps the oars and the dog.",
        )
    val mine =
        texts.take(versions).mapIndexed { index, words -> Ledgers.Version(ThreadId("chat$index"), index + 1, words) }
    private val came = Ledgers.Came(ContactId("moor"), ThreadId("moor"), CAME, "Under the old lamp. I like that.")
    val faces =
        List(people) { index -> Contact(ContactId("p$index"), names[index % names.size], kind = ContactKind.PERSON) }
    val leak = Ledgers.Leak(QUESTION, came, mine.toPersistentList(), persistentListOf())
    val page =
        LeakPage(
            QUESTION,
            "Those are your words. Whose copy is it?",
            LeakLine("Moor", "21:47", came.words),
            mine
                .mapIndexed { index, it -> it to LeakLine(names[index], "18:2$index", it.words) }
                .toMap()
                .toPersistentMap(),
            faces.toPersistentList(),
        )

    private companion object {
        const val QUESTION = 4
        const val CAME = 9
    }
}

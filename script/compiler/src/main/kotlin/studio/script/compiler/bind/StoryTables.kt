package studio.script.compiler.bind

import studio.script.compiler.read.TomlSource
import studio.script.model.story.EpisodeTable
import studio.script.model.story.TitleTable

/**
 * Every table a writer can fill beside the script. A phase adds its one line under its own number and nothing else: the
 * type of the table already says what the TOML may hold. Its keys are explained to the writer in `docs/bindings/<name>.md`.
 */
internal class StoryTables(
    val episode: List<EpisodeTable<*>>,
    val title: List<TitleTable<*>>,
) {
    companion object {
        /** Rows of one episode, `[[name]]` in `eNN.bind.toml`. */
        private val rows =
            listOf<EpisodeTable<*>>(
                // 52
                // 53
                // 54
                // 57
                // 58
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                // 71
                // 72
                // 73
            )

        /** Files of the whole title, `book/<name>.toml`. */
        private val books =
            listOf<TitleTable<*>>(
                // 52
                // 53
                // 54
                // 57
                // 58
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                // 71
                // 72
                // 73
            )

        val all = StoryTables(rows, books)
    }
}

/** The part of a binding file that only the types of its tables can read, once every line of the script has its number. */
internal class StoryToml(
    val file: String,
    val source: TomlSource,
    val tables: StoryTables,
)

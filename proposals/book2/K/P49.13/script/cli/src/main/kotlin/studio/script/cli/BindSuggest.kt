package studio.script.cli

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.WRITE
import studio.script.compiler.assist.BindDraft

/** Only the enrolled host may choose the existing local episode directory and validate the draft. */
internal class BindSuggest(
    private val resolve: (String, Int) -> Input?,
    private val compiles: (Input, String) -> Boolean,
) {
    class Input(val directory: Path, val sites: List<BindDraft.Site>, val instruments: Map<String, String>)

    fun run(args: List<String>): Int {
        if (args.size != 2 || args.first().isBlank() || args.first().any { it.isISOControl() }) return 2
        val episode = args.last().toIntOrNull()?.takeIf { it > 0 } ?: return 2
        return try {
            val input = resolve(args.first(), episode) ?: return 1
            val draft = BindDraft.render(BindDraft.suggest(input.sites, input.instruments))
            if (!compiles(input, draft)) return 1
            val staged = Files.createTempFile(input.directory, ".bind-", ".tmp")
            try {
                Files.newBufferedWriter(staged, WRITE).use { it.write(draft) }
                // Publish the closed file in one no-replace operation. Never unlink the target.
                Files.createLink(input.directory.resolve("e$episode.bind.toml"), staged)
            } finally {
                Files.deleteIfExists(staged)
            }
            0
        } catch (_: UnsupportedOperationException) {
            1
        } catch (_: IOException) {
            1
        } catch (_: IllegalArgumentException) {
            1
        }
    }
}

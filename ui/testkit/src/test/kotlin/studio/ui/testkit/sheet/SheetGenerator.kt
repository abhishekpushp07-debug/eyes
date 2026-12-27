package studio.ui.testkit.sheet

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Host-side generator. It only reads files already recorded by tests. */
internal object SheetGenerator {
    private const val FOLDER = "docs/book1/screens"
    private const val DEPTH = 2
    private const val FIELDS = 5
    private val checkpoints =
        mapOf(
            "lock" to (Chapter.OPEN to "Open the first notification"),
            "conversation" to (Chapter.CONVERSATION to "Enter the conversation"),
            "proof" to (Chapter.PROOF to "Answer with evidence"),
            "tool" to (Chapter.TOOLS to "Inspect the question"),
            "day" to (Chapter.DAY to "Read the day page"),
            "ending" to (Chapter.DAY to "Reach the end of the episode"),
        )

    @JvmStatic
    fun main(args: Array<String>) {
        val (path, mode) = args
        val root = Path.of(path).toRealPath()
        val preview = mode.toBooleanStrict()
        val folder = root.resolve(FOLDER)
        val output =
            if (preview) {
                root.resolve("ui/testkit/build/reports/screens-preview.html")
            } else {
                folder.resolve("index.html")
            }
        val guide = Files.readAllLines(folder.resolve("guide.tsv")).map(::reference)
        val journey = if (preview) emptyList() else live(root, args.last())
        val frames = (guide + journey).sortedBy { it.placement.chapter }
        val counts = census(root)
        val document = ContactSheet.render(root, frames, counts)
        Files.createDirectories(output.parent)
        val temporary = Files.createTempFile(output.parent, "review-", ".tmp")
        try {
            Files.writeString(temporary, document)
            Files.move(temporary, output, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
        System.out.appendLine(
            "screens=${frames.size} pairs=${frames.count { it.dark != null }} episode=${journey.size}",
        )
        System.out.appendLine("modules=${counts.size} goldens=${counts.values.sum()} file=${root.relativize(output)}")
    }

    private fun reference(line: String): JourneyFrame {
        val fields = line.split('\t')
        require(fields.size == FIELDS)
        val (chapter, module, file, layout, caption) = fields
        val folder = module.removePrefix(":").replace(':', '/')
        val path = Path.of(folder, "src/test/snapshots", file)
        val night = file.contains("-night-")
        val other =
            when (layout) {
                "pair" -> path.resolveSibling(file.replace("-notnight-", "-night-"))
                "single" -> null
                else -> error("Unknown screen layout")
            }
        return JourneyFrame(module, caption, path, other, Placement(Chapter.valueOf(chapter.uppercase()), night))
    }

    private fun live(
        root: Path,
        revision: String,
    ): List<JourneyFrame> {
        val folder = root.resolve(EPISODE_FOLDER)
        val manifest = folder.resolve("complete.txt")
        require(Files.isRegularFile(manifest, NOFOLLOW_LINKS) && manifest.toRealPath() == manifest) {
            "Run the Episode 1 capture test before building the complete sheet"
        }
        val names = Files.readAllLines(manifest)
        require(names.size == checkpoints.size) { "Incomplete Episode 1 capture set" }
        val hashes = CaptureReport.read(root, names, revision)
        return checkpoints.map { (stage, entry) ->
            val file = names.single { it.startsWith("$stage-w") }
            val placement =
                Placement(
                    entry.first,
                    night = file.contains("-night-"),
                    episode = true,
                    captureHash = hashes.getValue(file),
                )
            JourneyFrame(":app", entry.second, folder.resolve(file), placement = placement)
        }
    }

    private fun census(root: Path): Map<String, Int> =
        buildMap {
            Files.walk(root, DEPTH).use { paths ->
                paths.forEach { module ->
                    val folder = module.resolve("src/test/snapshots")
                    if (Files.isDirectory(folder, NOFOLLOW_LINKS) && folder.toRealPath() == folder) {
                        val total =
                            Files.list(folder).use { files ->
                                files
                                    .filter {
                                        Files.isRegularFile(it, NOFOLLOW_LINKS) && it.toString().endsWith(".png")
                                    }.count()
                            }
                        put(root.relativize(module).joinToString(":", prefix = ":"), Math.toIntExact(total))
                    }
                }
            }
        }
}

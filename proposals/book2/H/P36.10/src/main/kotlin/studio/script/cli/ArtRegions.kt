package studio.script.cli

import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** Dispatch against one selected title. The compiler supplies the parser and the image checks. */
internal object ArtRegions {
    data class Image(
        val asset: String,
        val path: String,
        val currentBlock: String,
        val width: Int,
        val height: Int,
        val scan: Boolean = false,
    )

    data class Target(val asset: String, val question: String, val option: String, val region: String)

    data class Region(val id: String, val shape: String, val coords: List<Double>, val label: String)

    data class Block(val asset: String, val regions: List<Region>, val scan: Boolean = false)

    fun run(
        args: Array<String>,
        images: List<Image>,
        targets: List<Target>,
        output: PrintStream,
        parse: (String) -> Block,
        validate: (Image, Block) -> List<String>,
        read: (String) -> String = { Files.readString(Path.of(it)) },
    ): Int {
        val check = args.getOrNull(2) == "--check"
        if (args.take(2) != listOf("art", "regions") || args.size != (if (check) 4 else 3) ||
            args.last().isBlank() || args.last().startsWith("-")
        ) {
            output.println("Usage: studioc art regions <asset> | studioc art regions --check <file>")
            return 2
        }
        val block = if (check) {
            try {
                parse(read(args.last()))
            } catch (_: IOException) {
                output.println("Cannot read region export")
                return 1
            } catch (_: IllegalArgumentException) {
                output.println("Invalid region export")
                return 1
            }
        } else null
        val asset = block?.asset ?: args.last()
        val image = images.singleOrNull { it.asset == asset }
        if (asset.isBlank() || image == null || image.path.isBlank() || image.width <= 0 || image.height <= 0) {
            output.println("Expected one resolved image for $asset")
            return 1
        }
        if (block == null) {
            output.println(image.path)
            output.print(image.currentBlock)
            return 0
        }

        val errors = mutableListOf<String>()
        if (block.scan != image.scan) errors += "Wrong binding kind for $asset"
        val ids = mutableSetOf<String>()
        for (region in block.regions) {
            if (region.id.isBlank()) {
                if (!block.scan) errors += "Missing region ID"
            } else if (!ids.add(region.id)) errors += "Duplicate region ${region.id}"
            if (region.label.isBlank()) errors += "Missing label or scan words"
        }
        if (block.scan == image.scan) errors += validate(image, block)
        for (target in targets) {
            if (target.asset == asset && target.region !in ids) {
                errors += "Question ${target.question} option ${target.option} loses region ${target.region}"
            }
        }
        errors.forEach(output::println)
        return if (errors.isEmpty()) 0 else 1
    }
}

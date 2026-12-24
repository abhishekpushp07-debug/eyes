package studio.script.compiler

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.Severity
import studio.script.compiler.bind.Binder
import studio.script.compiler.report.Coverage
import studio.script.model.pack.PackCodec
import java.nio.file.Files
import java.nio.file.Path

/** Only numbers leave the compiler. Coverage is measured on bound nodes, never copied from a brief. */
internal object SliceFacts {
    @JvmStatic
    fun main(args: Array<String>) {
        val output = Path.of(args.single())
        val source = storySource()
        val bound = Binder.bind(source, storyTree(source))
        val coverage = Coverage.measure(bound).single { it.episode == FIRST }
        val result = Compiler.compile(source)
        val report =
            buildJsonObject {
                put("errors", result.problems.count { it.severity == Severity.ERROR })
                put("bindingErrors", bound.problems.count { it.severity == Severity.ERROR })
                put("choices", coverage.choices)
                put("targets", coverage.targets)
                put("pins", coverage.pins)
                put("assets", coverage.assets)
                put(
                    "episodes",
                    buildJsonArray {
                        for (pack in result.packs) {
                            val header =
                                PackCodec.V1
                                    .decode(pack)
                                    .getOrNull()
                                    ?.header ?: continue
                            add(
                                buildJsonObject {
                                    put("episode", header.episode)
                                    put("bytes", pack.size)
                                },
                            )
                        }
                    },
                )
            }
        Files.createDirectories(output.parent)
        Files.writeString(output, report.toString())
    }

    private const val FIRST = 1
}

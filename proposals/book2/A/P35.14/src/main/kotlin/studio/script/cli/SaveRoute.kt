package studio.script.cli

import java.nio.file.Files
import java.nio.file.Path
import studio.engine.query.RouteReport
import studio.engine.query.RouteReport.Finished
import studio.engine.query.RouteReport.Input
import studio.engine.query.RouteReport.MiniExport
import studio.engine.query.RouteReport.State

/** Developer command for the synthetic internal-route-v1 fixture format only. */
internal class SaveRoute(private val report: RouteReport) {
    fun run(args: List<String>) {
        val console = checkNotNull(System.console()) { "Interactive terminal required" }
        val text = prepare(args)
        console.writer().print(text)
        console.flush()
    }

    // Numeric parse exceptions can echo the raw input into the caller's logs.
    private fun String.number() = requireNotNull(toIntOrNull()) { "Invalid numeric field" }

    internal fun prepare(args: List<String>): String {
        require(args.size == 3 && args.take(2) == listOf("save", "--route"))
        require(args.last().isNotBlank() && !args.last().startsWith('-'))
        val file = Path.of(args.last())
        require(Files.isRegularFile(file))
        val limit = 1 shl 20
        val bytes = Files.newInputStream(file).use { it.readNBytes(limit + 1) }
        require(bytes.size <= limit) { "Oversized fixture" }
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        val rows = text.removeSuffix("\n").removeSuffix("\r").lineSequence().iterator()
        fun row(): List<String> {
            require(rows.hasNext()) { "Truncated fixture" }
            return rows.next().split(' ', limit = 5).also { fields ->
                require(fields.none { it.isBlank() })
            }
        }

        val header = row()
        require(header.size == 4 && header[0] == "internal-route-v1" && header[3] == "opted-in")
        val finished = mutableListOf<Finished>()
        var active: Int? = null
        while (rows.hasNext()) {
            val start = row()
            if (start[0] == "active") {
                require(start.size == 2 && !rows.hasNext())
                active = start[1].number()
                break
            }
            require(start[0] == "episode" && start.size == 3)
            val inputs = mutableListOf<Input>()
            val flags = mutableSetOf<String>()
            val pins = mutableSetOf<String>()
            val meters = mutableMapOf<String, Int>()
            val facts = mutableMapOf<String, String>()
            while (true) {
                val fields = row()
                when (fields[0]) {
                    "pick" -> {
                        require(fields.size == 3)
                        inputs.add(Input(fields[1], fields[2].number()))
                    }
                    "timeout" -> {
                        require(fields.size == 2)
                        inputs.add(Input(fields[1], null))
                    }
                    "flag" -> require(fields.size == 2 && flags.add(fields[1]))
                    "pin" -> require(fields.size == 2 && pins.add(fields[1]))
                    "meter" -> require(fields.size == 3 && meters.put(fields[1], fields[2].number()) == null)
                    "fact" -> require(fields.size == 3 && facts.put(fields[1], fields[2]) == null)
                    "end" -> {
                        require(fields.size == 1)
                        break
                    }
                    else -> throw IllegalArgumentException("Unknown fixture row")
                }
            }
            finished.add(Finished(start[1].number(), start[2].number(), inputs, State(flags, pins, meters, facts)))
        }
        return report.render(MiniExport(header[1], header[2], true, finished, active))
    }
}

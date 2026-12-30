package studio.script.cli

import studio.script.cli.round.RobotSeasons
import studio.sim.SimStudio
import studio.sim.StepFrame
import java.nio.file.Files
import java.nio.file.Path

/** A debugger journal is UTF-8, one serialized input per line. The user explicitly selects the output path. */
internal fun writerCommands(root: Path): WriterCommands<StepFrame, String> {
    val studio = SimStudio(root)
    val report = System.getProperty("studio.sim.reportDirectory")?.let(Path::of)
    val simulation = SimCommand(RobotSeasons(root, studio)::run) { request -> studio.run(request, report) }
    val display = StepDisplay<StepFrame, String>(StepFrame::delivery, studio::label, StepFrame::dump)
    val stepping =
        StepCommand(
            studio::step,
            StepFrame::moves,
            display,
            { name -> root.resolve(name).takeIf { Files.isRegularFile(it) }?.let { Files.readAllLines(it) } },
            { name, lines -> Files.write(root.resolve(name), lines) },
        )
    return WriterCommands(simulation, stepping, FirstCommand(studio::standard))
}

package studio.sim

import kotlinx.serialization.json.Json
import studio.engine.vm.Input
import java.nio.file.Files
import java.nio.file.Path

/** Each line is an accepted input for the step command. The first failed run owns the file. */
internal fun writeFailure(
    path: Path,
    failure: FailedRun<Input>?,
) {
    if (failure == null) {
        Files.deleteIfExists(path)
    } else {
        Files.writeString(path, failure.journal.joinToString("\n") { Json.encodeToString(Input.serializer(), it) })
    }
}

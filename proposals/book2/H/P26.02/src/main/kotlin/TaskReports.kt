import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.IdentityHashMap

/** One listener per build. The supervisor owns scratch and all report writers. */
internal class TaskReports(
    owner: ProducerSwitch,
    producers: List<ProducerSwitch.Producer>,
    private val scratch: Path,
) : AutoCloseable {
    private val run = owner.open(producers)
    private class Directory(val path: Path, val key: Any)
    private val outputs = IdentityHashMap<Any, Directory>()

    private fun directoryKey(path: Path): Any {
        val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        require(attributes.isDirectory)
        return requireNotNull(attributes.fileKey())
    }

    @Synchronized
    fun start(task: Any, path: String): Path? {
        if (!run.beforeRead(task, path)) return null
        return try {
            val dir = Files.createTempDirectory(scratch, "reports-")
            outputs[task] = Directory(dir, directoryKey(dir))
            dir
        } catch (failure: Exception) {
            run.cancel()
            throw failure
        }
    }

    fun afterTest(task: Any, path: String, className: String?, name: String, passed: Boolean): Boolean {
        if (className.isNullOrBlank() || name.isBlank()) {
            run.cancel()
            return false
        }
        return run.result(task, path, reportId(className, name), passed)
    }

    // Called after the task's event stream and XML writer have both closed.
    @Synchronized
    fun finish(task: Any, path: String, outcome: ProducerSwitch.Outcome): Boolean {
        val files = try {
            val dir = requireNotNull(outputs.remove(task))
            require(outcome == ProducerSwitch.Outcome.FRESH && directoryKey(dir.path) == dir.key)
            Files.newDirectoryStream(dir.path).use { entries ->
                entries.map { file ->
                    val name = file.fileName.toString()
                    require(name.startsWith("TEST-") && name.endsWith(".xml"))
                    require(Files.isRegularFile(file, NOFOLLOW_LINKS))
                    file
                }
            }
        } catch (_: Exception) {
            run.cancel()
            return false
        }
        return run.drainXml(task, path, outcome, files)
    }

    fun consume(readInputs: () -> ProducerSwitch.Inputs, effect: (List<LedgerEligibility.Row>) -> Unit) =
        run.consume(readInputs, effect)

    override fun close() = run.cancel()
}

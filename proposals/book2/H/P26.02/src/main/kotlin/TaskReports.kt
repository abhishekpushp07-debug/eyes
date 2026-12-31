import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.HexFormat
import java.util.IdentityHashMap

/** One listener per build. The supervisor owns scratch and all report writers. */
internal class TaskReports(
    owner: ProducerSwitch,
    producers: List<ProducerSwitch.Producer>,
    private val scratch: Path,
) : AutoCloseable {
    private val run = owner.open(producers)
    private class Directory(val path: Path, val key: Any, val producerPath: String)
    private class Started(val task: Any, val path: String, val case: String)
    private val running = IdentityHashMap<Any, Started>()
    private val seen = java.util.Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
    private val reportKeys = mutableSetOf<Any>()
    private data class Report(val key: Any, val digest: String)
    private val finished = mutableMapOf<Directory, Map<Path, Report>>()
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
            outputs[task] = Directory(dir, directoryKey(dir), path)
            dir
        } catch (failure: Exception) {
            run.cancel()
            throw failure
        }
    }

    private fun reject(): Boolean {
        run.cancel()
        return false
    }

    @Synchronized
    fun beforeTest(task: Any, path: String, descriptor: Any, className: String?, name: String): Boolean {
        if (outputs[task]?.producerPath != path || !seen.add(descriptor)) return reject()
        if (className.isNullOrBlank() || name.isBlank()) return reject()
        val caseId = reportId(className, name)
        if (!run.admit(task, path, caseId)) return false
        running[descriptor] = Started(task, path, caseId)
        return true
    }

    @Synchronized
    fun afterTest(task: Any, path: String, descriptor: Any, passed: Boolean, caseId: String? = null): Boolean {
        val started = running.remove(descriptor) ?: return reject()
        if (started.task !== task || started.path != path || (caseId != null && started.case != caseId)) return reject()
        return run.result(task, path, started.case, passed)
    }

    private fun snapshot(dir: Directory): Map<Path, Report> {
        require(directoryKey(dir.path) == dir.key)
        return Files.newDirectoryStream(dir.path).use { entries ->
            entries.associateWith { file ->
                val name = file.fileName.toString()
                require(name.startsWith("TEST-") && name.endsWith(".xml"))
                val attrs = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                require(attrs.isRegularFile)
                val digest = MessageDigest.getInstance("SHA-256")
                Files.newInputStream(file, NOFOLLOW_LINKS).use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                Report(requireNotNull(attrs.fileKey()), HexFormat.of().formatHex(digest.digest()))
            }
        }
    }

    private fun unchanged(): Boolean = try {
        finished.all { (dir, files) -> snapshot(dir) == files }
    } catch (_: Exception) {
        false
    }

    // Called after the task's event stream and XML writer have both closed.
    @Synchronized
    fun finish(task: Any, path: String, outcome: ProducerSwitch.Outcome): Boolean {
        val files = try {
            require(running.values.none { it.task === task })
            val dir = requireNotNull(outputs.remove(task))
            require(outcome == ProducerSwitch.Outcome.FRESH)
            val reports = snapshot(dir)
            require(reports.values.all { reportKeys.add(it.key) })
            finished[dir] = reports
            reports.keys
        } catch (_: Exception) {
            run.cancel()
            return false
        }
        return run.drainXml(task, path, outcome, files)
    }

    // A terminal supervisor callback must retire even an incomplete invocation.
    @Synchronized
    fun complete(
        succeeded: Boolean,
        readInputs: () -> ProducerSwitch.Inputs,
        effect: (List<LedgerEligibility.Row>) -> Unit,
    ): Boolean = try {
        succeeded && unchanged() && run.consume(readInputs) { rows ->
            check(unchanged()) { "Test reports changed during ledger validation" }
            effect(rows)
        }
    } finally {
        close()
    }

    @Synchronized
    override fun close() {
        run.cancel()
        running.clear()
        seen.clear()
        finished.clear()
        outputs.clear()
        reportKeys.clear()
    }
}

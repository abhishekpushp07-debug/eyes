import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.ConcurrentHashMap

/** One shared supervisor per JVM. All producers use the same private directory per checkout. */
internal object CheckoutBuild {
    // Opening then closing another descriptor can drop the process's file lock on Unix.
    private val held = ConcurrentHashMap.newKeySet<Path>()

    fun run(directory: Path, build: (ProducerSwitch, Path) -> Unit): Boolean {
        val root = directory.toRealPath()
        if (!held.add(root)) return false
        try {
            FileChannel.open(root.resolve("producer.lock"), CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
                val lease = channel.tryLock() ?: return false
                lease.use {
                    val scratch = Files.createTempDirectory(root, "build-")
                    ProducerSwitch().use { build(it, scratch) }
                }
            }
            return true
        } finally {
            held.remove(root)
        }
    }
}

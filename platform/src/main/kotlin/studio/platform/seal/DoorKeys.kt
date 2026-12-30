package studio.platform.seal

import android.content.Context
import studio.kernel.TitleId
import studio.script.model.seal.Door
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The keys of the doors through which a player came in on this phone. They lie in the folder that is never backed up,
 * closed by a key that never leaves the phone. What cannot be kept or read is asked for again: a phone that forgets costs the
 * his invitation a second time, never the evening.
 */
public class DoorKeys private constructor(
    place: Lazy<File>,
    private val vault: Vault,
) {
    // Android makes this folder as soon as somebody asks for its name. The first who asks stands on a thread that may wait.
    private val folder: File by place

    internal constructor(folder: File, vault: Vault) : this(lazyOf(folder), vault)

    public constructor(context: Context) : this(lazy { File(context.noBackupFilesDir, "doors") }, PhoneVault)

    private val open = ConcurrentHashMap<String, ByteArray>()
    private val lost = ConcurrentHashMap.newKeySet<TitleId>()

    /** The key of this door, or nothing when the player has to show his invitation. */
    public fun key(
        title: TitleId,
        door: Door,
    ): ByteArray? {
        val name = name(title, door)
        return open[name] ?: read(title, name)?.also { open[name] = it }
    }

    private fun read(
        title: TitleId,
        name: String,
    ): ByteArray? {
        val file = File(folder, name)
        if (!file.isFile) return null
        val key =
            try {
                vault.open(file.readBytes(), name)
            } catch (_: IOException) {
                null
            }
        if (key == null) lost.add(title) else lost.remove(title)
        return key
    }

    /** True when he was in before and this phone can no longer read his key. That deserves a sentence of its own. */
    public fun lost(title: TitleId): Boolean = title in lost

    /** True when somebody came in through a door of this title on this phone. It asks the disk and opens nothing. */
    public fun known(title: TitleId): Boolean = File(folder, title.value).isDirectory

    /** Lets the player in now, whatever happens. True when the next start will know him too. */
    public fun keep(
        title: TitleId,
        door: Door,
        key: ByteArray,
    ): Boolean {
        val name = name(title, door)
        open[name] = key
        lost.remove(title)
        val closed = vault.close(key, name)
        val file = File(folder, name)
        val half = File(folder, "$name$HALF")
        // What an earlier evening kept is better than nothing.
        if (closed == null && file.length() > NOTHING) return false
        return try {
            file.parentFile?.mkdirs()
            // An empty file opens nothing, and the next start still knows that he was in.
            half.writeBytes(closed ?: ByteArray(NOTHING))
            half.renameTo(file) && closed != null
        } catch (_: IOException) {
            false
        }
    }

    /** True when no key of this title is left on this phone. */
    public fun forget(title: TitleId): Boolean {
        open.keys.removeAll { it.startsWith("$title/") }
        lost.remove(title)
        return File(folder, title.value).deleteRecursively()
    }

    public fun forgetAll(): Boolean {
        open.clear()
        lost.clear()
        return folder.deleteRecursively()
    }

    private fun name(
        title: TitleId,
        door: Door,
    ) = "$title/${door.mark}"

    private companion object {
        const val HALF = ".half"
        const val NOTHING = 0
    }
}

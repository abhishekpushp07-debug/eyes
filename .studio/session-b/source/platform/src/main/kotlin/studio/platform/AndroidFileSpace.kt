package studio.platform

import android.content.Context
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.FileSpace
import studio.kernel.TitleId
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** One directory in app-private storage. Neither title IDs nor file names may contain path components. */
public class AndroidFileSpace private constructor(
    private val directory: File,
) : FileSpace {
    public constructor(context: Context, title: TitleId) : this(titleRoot(context, title))

    override fun read(name: String): ByteArray? {
        val file = resolve(name)
        return if (file.exists()) file.readBytes() else null
    }

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        val file = resolve(name)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create private storage")
        FileOutputStream(file).use { it.write(bytes) }
    }

    override fun sync(name: String) {
        val file = resolve(name)
        if (!file.isFile) throw IOException("Missing temporary file")
        FileOutputStream(file, true).use { it.fd.sync() }
    }

    override fun rename(
        from: String,
        to: String,
    ): Boolean = resolve(from).renameTo(resolve(to))

    override fun delete(name: String) {
        val file = resolve(name)
        if (file.exists() && !file.delete()) throw IOException("Cannot delete file")
    }

    override fun list(): PersistentList<String> {
        if (!directory.exists()) return kotlinx.collections.immutable.persistentListOf()
        val files = directory.listFiles() ?: throw IOException("Cannot read private storage")
        return files
            .filter { it.isFile }
            .map { it.name }
            .sorted()
            .toPersistentList()
    }

    private fun resolve(name: String): File {
        require(fileName.matches(name))
        val file = File(directory, name)
        if (file.canonicalFile.parentFile != directory.canonicalFile) throw IOException("Invalid storage path")
        return file
    }

    public companion object {
        private val fileName = Regex("[a-zA-Z0-9_-]+(?:[.][a-zA-Z0-9_-]+)*")

        internal fun global(context: Context): AndroidFileSpace = AndroidFileSpace(context.filesDir)

        private fun titleRoot(
            context: Context,
            title: TitleId,
        ): File {
            require(TitleId.of(title.value).getOrNull() != null)
            val root = context.filesDir.canonicalFile
            val folder = File(root, "saves/${title.value}")
            require(folder.canonicalFile == folder)
            return folder
        }
    }
}

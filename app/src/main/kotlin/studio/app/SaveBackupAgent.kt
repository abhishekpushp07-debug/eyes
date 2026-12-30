package studio.app

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import studio.engine.save.AtomicStore
import studio.kernel.TitleId
import studio.platform.seal.DoorKeys
import java.io.File

/** Android's backup XML cannot match suffixes inside dynamic title directories. */
public class SaveBackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        filesToKeep(this).forEach { fullBackupFile(it, data) }
    }

    // This app opts into full backup only.
    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput,
        newState: ParcelFileDescriptor,
    ): Unit = Unit

    override fun onRestore(
        data: BackupDataInput,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?,
    ): Unit = Unit
}

/** What a new phone gets from the old one. The door of a sealed title promises that all of it stays on this phone. */
internal fun filesToKeep(context: Context): List<File> {
    val root = context.filesDir.canonicalFile
    val doors = DoorKeys(context)
    val saves =
        File(root, "saves").listFiles().orEmpty().filter { folder ->
            TitleId.of(folder.name).getOrNull()?.let { !doors.known(it) } ?: false
        }
    val files = saves.map { File(it, AtomicStore.MAIN) } + File(root, "settings.json")
    return files.filter { it.isFile && it.canonicalFile == it }
}

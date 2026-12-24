package studio.app

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import studio.engine.save.AtomicStore
import studio.kernel.TitleId
import java.io.File

/** Android's backup XML cannot match suffixes inside dynamic title directories. */
public class SaveBackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        val root = filesDir.canonicalFile
        include(File(root, "settings.json"), data)
        for (folder in File(root, "saves").listFiles().orEmpty()) {
            if (TitleId.of(folder.name).getOrNull() == null) continue
            include(File(folder, AtomicStore.MAIN), data)
        }
    }

    private fun include(
        file: File,
        data: FullBackupDataOutput,
    ) {
        if (file.isFile && file.canonicalFile == file) fullBackupFile(file, data)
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

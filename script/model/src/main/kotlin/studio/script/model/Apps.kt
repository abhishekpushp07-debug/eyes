@file:UseSerializers(AppIdSerializer::class, AssetIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ValidationScope

@Serializable
public data class AppDef(
    val id: AppId,
    val kind: String,
    val label: String,
    val icon: AssetId? = null,
    val dock: Boolean = false,
) {
    public companion object {
        public val defaults: List<AppDef> =
            buildList {
                add(AppDef(AppId("chat"), "chat", "Chats", dock = true))
                add(AppDef(AppId("messages"), "messages", "Messages"))
                add(AppDef(AppId("files"), "files", "Files"))
                add(AppDef(AppId("ledger"), "ledger", "Ledger"))
                add(AppDef(AppId("evidence"), "evidence", "Evidence"))
                add(AppDef(AppId("recorder"), "recorder", "Recorder"))
            }
    }
}

internal fun ValidationScope.checkApps(apps: List<AppDef>) {
    uniqueIds("apps", apps.map { it.id })
}

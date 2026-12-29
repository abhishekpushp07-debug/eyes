package studio.script.model

import studio.kernel.AppId
import studio.kernel.TitleId

internal fun <T> Collection<T>.frozenList(): List<T> = toList()

object ThreadIdSerializer
object ContactIdSerializer
object AppIdSerializer
object FrozenListSerializer

data class AppDef(val id: AppId, val kind: String, val label: String)
data class TitleManifest(
    val id: TitleId,
    val name: String,
    val version: Int,
    val engineApi: Int,
    val seasons: Collection<Unit>,
    val vocab: Vocab,
    val apps: List<AppDef>,
)
data class Vocab(
    val groupPrefix: String = "GROUP",
    val smsPrefix: String = "SMS",
    val archivePrefix: String = "ARCHIVE",
    val appNames: Set<String> = emptySet(),
)

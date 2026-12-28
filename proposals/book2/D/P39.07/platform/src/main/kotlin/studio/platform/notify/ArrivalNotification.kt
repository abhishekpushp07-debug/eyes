package studio.platform.notify

/** The public projection cannot carry the private sender or line. */
internal data class PublicArrival(val titleName: String, val label: String)
internal data class ArrivalNotification(
    val titleId: String,
    val sender: String,
    val line: String,
    val publicVersion: PublicArrival,
) {
    val subText get() = publicVersion.titleName
    val privateVisibility = true
    val category: String? = null
    val shortcutId: String? = null
}

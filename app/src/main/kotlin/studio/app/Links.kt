package studio.app

import android.content.Intent
import androidx.compose.runtime.Immutable
import studio.kernel.TitleId
import java.net.URI
import java.net.URISyntaxException

@Immutable
internal data class TitleLink(
    val id: TitleId,
    val episode: Int? = null,
)

internal val StudioActivity.launchLink: TitleLink?
    get() = intent.internalLink(packageName)

internal fun Intent.internalLink(installedPackage: String): TitleLink? {
    val target = component ?: return null
    if (target.packageName != installedPackage || target.className != StudioActivity::class.java.name) return null
    if (action != Intent.ACTION_VIEW) return null
    return dataString?.let(::parseTitleLink)
}

private val episodePart = Regex("episode=([1-9][0-9]*)")

/** Use the raw path and query. Encoded separators, duplicates and extra keys have no meaning here. */
internal fun parseTitleLink(raw: String): TitleLink? {
    val uri =
        try {
            URI(raw)
        } catch (_: URISyntaxException) {
            return null
        }
    if (uri.scheme != "studio" || uri.rawAuthority != "title" || uri.rawFragment != null) return null
    val id = TitleId.of(uri.rawPath.removePrefix("/")).getOrNull() ?: return null
    val query = uri.rawQuery ?: return TitleLink(id)
    val episode =
        episodePart
            .matchEntire(query)
            ?.groupValues
            ?.last()
            ?.toIntOrNull() ?: return null
    return TitleLink(id, episode)
}

internal sealed interface LinkDestination {
    data class TitleScreen(
        val link: TitleLink,
    ) : LinkDestination

    data class Hub(
        val message: String,
    ) : LinkDestination
}

internal fun TitleLink.resolve(installed: Collection<TitleId>): LinkDestination =
    if (id in installed) LinkDestination.TitleScreen(this) else LinkDestination.Hub("Title not installed")

internal fun RootHost.routeStartup(
    link: TitleLink?,
    data: StartupData,
    restore: TitleId?,
) {
    when {
        data.catalog.getOrNull() == null -> current.value = unavailableLibrary(solo)
        link != null && solo == null -> selectPage(link, data)
        restore != null && data.restored == null -> current.value = RootState.Hub("Title not installed")
        restore != null -> boot(restore)
    }
}

/** Keep only the latest request while the catalog opens or a writer closes. */
internal fun RootHost.follow(link: TitleLink) {
    if (solo != null || graph.recovery.prompt.value != null) return
    pendingLink = link
    val data = startup.value ?: return
    if (exiting || data.catalog.getOrNull() == null) return
    if (current.value is RootState.Hub) selectPage(link, data) else exit()
}

private fun RootHost.selectPage(
    link: TitleLink,
    startup: StartupData,
) {
    pendingLink = null
    settingsVisible.value = false
    resetPrompt.value = null
    val installed = startup.catalog.getOrNull()?.map { it.entry.id }
    val destination = installed?.let { link.resolve(it) }
    detail.value = (destination as? LinkDestination.TitleScreen)?.link?.id
    current.value = RootState.Hub((destination as? LinkDestination.Hub)?.message)
}

package studio.apps.chat

import studio.kernel.AppId
import studio.ui.phone.shell.PhoneNavigator

internal object NoPhotoNavigation : PhoneNavigator<Unit, Unit> {
    override fun open(
        app: AppId,
        route: Unit,
    ): Unit = error("Unexpected open")

    override fun push(route: Unit): Unit = error("Unexpected push")

    override fun back(): Unit = error("Unexpected back")

    override fun home(): Unit = error("Unexpected home")

    override fun showSurface(request: Unit): Unit = error("Unexpected surface")
}

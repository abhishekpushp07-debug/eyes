package studio.ui.phone.shell

import studio.kernel.AppId

/** The root supplies the route and request types. Plugins never need to see the stack. */
public interface PhoneNavigator<in R, in Request> {
    public fun open(
        app: AppId,
        route: R,
    )

    public fun push(route: R)

    public fun back()

    public fun home()

    public fun showSurface(request: Request)
}

internal class ShellNavigator<R, Request>(
    private val dispatch: (PhoneAction<R>) -> Unit,
    private val commitBack: () -> Unit,
    private val present: (Request) -> Unit,
) : PhoneNavigator<R, Request> {
    override fun open(
        app: AppId,
        route: R,
    ) = dispatch(PhoneAction.OpenApp(app, route))

    override fun push(route: R) = dispatch(PhoneAction.Push(route))

    override fun back() = commitBack()

    override fun home() = dispatch(PhoneAction.Home)

    override fun showSurface(request: Request) = present(request)
}

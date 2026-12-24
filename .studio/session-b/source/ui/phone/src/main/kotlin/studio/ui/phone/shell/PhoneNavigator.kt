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

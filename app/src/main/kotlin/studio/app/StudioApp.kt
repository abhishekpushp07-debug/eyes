package studio.app

import android.app.Application

public open class StudioApp : Application() {
    internal val graph: AppGraph by lazy { createGraph() }

    internal open fun createGraph(): AppGraph = AppGraph(this)

    internal open fun openTools(activity: StudioActivity): Boolean = false
}

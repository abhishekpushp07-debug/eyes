package studio.app

internal class CrashFlowApp : FrameApp() {
    override fun createGraph(): AppGraph = AppGraph(TestGraph(tasks, TestPacks()), this)
}

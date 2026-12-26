package studio.app

internal class SeasonFrameApp : FrameApp() {
    fun reportRenderedFallbacks() {
        System.out.appendLine("renderedFallbacks unavailable in release unit tests")
    }
}

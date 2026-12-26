package studio.app

internal class SeasonFrameApp : FrameApp() {
    fun reportRenderedFallbacks(): Unit = error("Season fallback observation requires the debug host")
}

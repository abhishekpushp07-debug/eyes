package studio.script.compiler.resolve

class MediaMessage(val caption: String, val media: List<Media>)
sealed interface Media {
    data object ForwardedLabel : Media
    class ForwardBundle(val what: String) : Media
    class VideoLoop(val description: String) : Media
    data object Photo : Media
    class Voice(val transcript: String?) : Media
}

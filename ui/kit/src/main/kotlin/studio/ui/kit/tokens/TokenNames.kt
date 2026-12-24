package studio.ui.kit.tokens

import androidx.compose.ui.graphics.Color

/** The accepted names and their setters come from the same immutable registry. */
internal val colorSetters: Map<String, ColorTokens.(Color) -> ColorTokens> =
    buildMap {
        put("surface0") { copy(surface0 = it) }
        put("surface1") { copy(surface1 = it) }
        put("surface2") { copy(surface2 = it) }
        put("surface3") { copy(surface3 = it) }
        put("onSurfaceHigh") { copy(onSurfaceHigh = it) }
        put("onSurfaceMedium") { copy(onSurfaceMedium = it) }
        put("onSurfaceLow") { copy(onSurfaceLow = it) }
        put("outline") { copy(outline = it) }
        put("accent") { copy(accent = it) }
        put("onAccent") { copy(onAccent = it) }
        put("danger") { copy(danger = it) }
        put("bubbleIn") { copy(bubbleIn = it) }
        put("bubbleOut") { copy(bubbleOut = it) }
        put("onBubbleIn") { copy(onBubbleIn = it) }
        put("onBubbleOut") { copy(onBubbleOut = it) }
        put("pill") { copy(pill = it) }
        put("link") { copy(link = it) }
        put("proofRight") { copy(proofRight = it) }
        put("proofPartial") { copy(proofPartial = it) }
        put("proofWrong") { copy(proofWrong = it) }
        put("pin") { copy(pin = it) }
        put("paper") { copy(paper = it) }
        put("onPaper") { copy(onPaper = it) }
        put("scrim") { copy(scrim = it) }
    }

public object TokenNames : Set<String> by colorSetters.keys

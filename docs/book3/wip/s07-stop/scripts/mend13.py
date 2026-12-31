import os
R=os.getcwd()+'/surfaces/src/main/kotlin/studio/surfaces/compare/'
def sub(f,pairs):
    s=open(R+f).read()
    for a,b in pairs:
        assert s.count(a)==1,(f,s.count(a),a)
        s=s.replace(a,b)
    open(R+f,'w').write(s)
sub('CompareForms.kt',[
('''import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
''','''import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
'''),
('''        BasicText(
            publication.interaction?.prompt.orEmpty(),
            style = Studio.type.header.copy(color = colors.onSurfaceHigh),
        )
        if (entries.isNotEmpty()) {
            val key = if (frame.showList) LexKeys.CHAT_BACK else LexKeys.DECISION_SHOW_OPTIONS
            answerAction(lex.text(key), body) { frame.showList = !frame.showList }
        }
        if (frame.showList) {
            for (row in entries) {
                if (!row.tried) answerAction(row.label, body) { feedback.confirm(publication, row, submit) }
            }
            return@Column
        }
        frame.pictures(body)
        frame.narration?.let { BasicText(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body) }
''','''        // On a small phone with large letters a finger brings the rest, and what he has to say yes to stays under it in sight.
        Column(
            Modifier.weight(FILL, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(SPACE.dp),
        ) {
            BasicText(
                publication.interaction?.prompt.orEmpty(),
                style = Studio.type.header.copy(color = colors.onSurfaceHigh),
            )
            if (entries.isNotEmpty()) {
                val key = if (frame.showList) LexKeys.CHAT_BACK else LexKeys.DECISION_SHOW_OPTIONS
                answerAction(lex.text(key), body) { frame.showList = !frame.showList }
            }
            if (frame.showList) {
                for (row in entries) {
                    if (!row.tried) answerAction(row.label, body) { feedback.confirm(publication, row, submit) }
                }
            } else {
                frame.pictures(body)
                frame.narration?.let { BasicText(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body) }
            }
        }
        if (frame.showList) return@Column
'''),
('''            BasicText(publication.toolMissLine ?: lex.text(LexKeys.TOOL_MISS_DEFAULT), style = body)
''','''            val missed = publication.toolMissLine ?: lex.text(LexKeys.TOOL_MISS_DEFAULT)
            BasicText(missed, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
'''),
('''private const val INSET = 16
''','''private const val INSET = 16
private const val FILL = 1f
'''),
])
sub('CompareGestures.kt',[
('''    compareSurface(labels, style, tap, frame.onSizeChanged { size = it }.transformable(gestures))
''','''    // Whole pictures have nowhere to go: one finger on them moves the page they lie on.
    val hands = Modifier.transformable(gestures, canPan = { transform.value.scale > ONE })
    compareSurface(labels, style, tap, frame.onSizeChanged { size = it }.then(hands))
'''),
])
sub('ComparisonRestore.kt',[
('''        save = { frame ->
            val spot = frame.ring.value
            if (spot == null) {
                emptyMap()
            } else {
                mapOf(OWNER to question, X to spot.x, Y to spot.y, OTHER to frame.elsewhere)
            }
        },
        restore = { saved ->
            val x = saved[X] as? Float
            val y = saved[Y] as? Float
            val other = saved[OTHER] as? Boolean
            if (question != saved[OWNER] || x == null || y == null || other == null) {
                null
            } else {
                takeIf { it.restore(ImagePoint(x, y), other) }
            }
        },
    )
''','''        save = { frame ->
            val (scale, pan) = frame.pose.value
            val spot = frame.ring.value
            val ring = spot?.let { mapOf(X to it.x, Y to it.y, OTHER to frame.elsewhere) }.orEmpty()
            ring + mapOf(OWNER to question, CLOSE to scale, RIGHT to pan.x, DOWN to pan.y)
        },
        restore = { saved ->
            takeIf { question == saved[OWNER] }?.also { frame ->
                val point = saved.point(X, Y)
                val other = saved[OTHER] as? Boolean
                if (point != null && other != null) frame.restore(point, other)
                val scale = (saved[CLOSE] as? Float)?.takeIf(Float::isFinite)
                val pan = saved.point(RIGHT, DOWN)
                if (scale != null && pan != null) frame.pose.value = WHOLE.change(scale, pan.x, pan.y, WHOLE.pan)
            }
        },
    )

/** An older build may have saved less, and what is no number is no place. */
private fun Map<String, Any?>.point(
    x: String,
    y: String,
): ImagePoint? {
    val (right, down) = listOf(x, y).map { (this[it] as? Float)?.takeIf(Float::isFinite) ?: return null }
    return ImagePoint(right, down)
}
'''),
('''private const val OTHER = "elsewhere"
''','''private const val OTHER = "elsewhere"
private const val CLOSE = "close"
private const val RIGHT = "right"
private const val DOWN = "down"
private val WHOLE = SharedTransform(1f, ImagePoint(0f, 0f))
'''),
])

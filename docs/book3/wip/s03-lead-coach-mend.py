import sys
def sub(f,*ps):
    t=open(f).read()
    for a,b in ps:
        assert t.count(a)==1,(f,a[:70],t.count(a)); t=t.replace(a,b)
    open(f,'w').write(t)
C='surfaces/src/main/kotlin/studio/surfaces/coach/'
sub(C+'GestureCoach.kt',('''        return if (reduceMotion) CoachHint.Caption(caption) else CoachHint.Demo(gesture)
    }
''','''        return if (reduceMotion) CoachHint.Caption(caption) else CoachHint.Demo(gesture)
    }

    /** The tool was closed before the hint had stood its time, so the next opening shows it again. */
    fun takeBack(surface: Surface) {
        seen = Collections.unmodifiableSet(seen - surface)
    }
'''))
sub(C+'CoachedSurface.kt',
('''        val still = Studio.reduceMotion
        val caption = Studio.lexicon.text(gesture.caption)
        var showing by remember(request.interaction.index) { mutableStateOf<CoachHint?>(null) }
        LaunchedEffect(request.interaction.index, still) {
            showing = coach.open(kind, gesture, enabled = true, reduceMotion = still, caption = caption)
            if (showing != null) {
                owner.intent(Intent.CoachSeen(playback, request.interaction.index, kind))
                delay(DURATION.toLong())
                showing = null
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            surface.Surface(request, host)
            when (val hint = showing ?: return@Box) {
                is CoachHint.Demo -> {
                    if (!still) showGestureCoach(hint, Studio.colors.onSurfaceHigh, Studio.type.label)
                }

                is CoachHint.Caption -> {
                    val colors = Studio.colors
                    BasicText(
                        hint.text,
                        Modifier.background(colors.surface2).padding(PAD.dp),
                        Studio.type.label.copy(color = colors.onSurfaceHigh),
                        maxLines = SINGLE,
                    )
                }
            }
        }
    }
}

private const val SINGLE = 1
private const val PAD = 12
private const val DURATION = 1200
''','''        val hint = shownHint(request.interaction.index)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            surface.Surface(request, host)
            if (hint is CoachHint.Demo && !Studio.reduceMotion) {
                showGestureCoach(hint, Studio.colors.onSurfaceHigh, Studio.type.label)
            }
            caption((hint as? CoachHint.Caption)?.text.orEmpty())
        }
    }

    /** It counts as seen when it has stood its time. */
    @Composable
    private fun shownHint(question: Int): CoachHint? {
        val still = Studio.reduceMotion
        val words = Studio.lexicon.text(gesture.caption)
        val reading = LocalAccessibilityManager.current.reading()
        var showing by remember(question) { mutableStateOf<CoachHint?>(null) }
        LaunchedEffect(question, still) {
            val hint = coach.open(kind, gesture, enabled = true, reduceMotion = still, caption = words)
            if (hint == null) return@LaunchedEffect
            showing = hint
            var stood = false
            try {
                delay(if (hint is CoachHint.Caption) reading else MOVE_MS)
                stood = true
            } finally {
                if (!stood) coach.takeBack(kind)
            }
            owner.intent(Intent.CoachSeen(playback, question, kind))
            showing = null
        }
        return showing
    }
}

/** The words in place of the movement. The empty place is always there, so a reader notices when they come. */
@Composable
private fun caption(words: String) {
    val spoken = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    val colors = Studio.colors
    val ground = if (words.isEmpty()) Modifier.size(REGION.dp) else Modifier.background(colors.surface2).padding(PAD.dp)
    BasicText(words, spoken.then(ground), Studio.type.label.copy(color = colors.onSurfaceHigh))
}

/** Somebody who set his phone to give him more time for words gets it here too. */
private fun AccessibilityManager?.reading(): Long =
    this?.calculateRecommendedTimeoutMillis(READ_MS, containsText = true) ?: READ_MS

private const val REGION = 1
private const val PAD = 12
private const val MOVE_MS = 1_200L
private const val READ_MS = 5_000L
'''),
('import androidx.compose.foundation.layout.padding\n','import androidx.compose.foundation.layout.padding\nimport androidx.compose.foundation.layout.size\n'),
('import androidx.compose.ui.unit.dp\n','import androidx.compose.ui.platform.AccessibilityManager\nimport androidx.compose.ui.platform.LocalAccessibilityManager\nimport androidx.compose.ui.semantics.LiveRegionMode\nimport androidx.compose.ui.semantics.liveRegion\nimport androidx.compose.ui.semantics.semantics\nimport androidx.compose.ui.unit.dp\n'))

"""P54.23, broken by somebody who did not build it. Module app. Gone since the first round, because they were no faults: the large film asked for and
found (a film has one file, whatever is asked), a broken file (what is broken is refused before it is read, and Android keeps what a stream throws to
itself), a file that is not on the list (the pack refuses the name as well)."""
HOME = "studio/app/book3"
FILES = {"s": "studio/app/book3/FilmSlot.kt", "f": "studio/app/book3/FilmStills.kt", "b": "studio/app/book3/BenchFiles.kt", "w": "studio/app/book3/P54Wiring.kt"}
CRITICAL = "level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL"
CUTS = [
    ("the poster is silent", "s", "still(contentDescription)", "still(contentDescription.takeIf { {off} })"),
    ("the film is opened before it runs", "s", "if (running) playback", "if (running || {on}) playback"),
    ("the film is not played", "s", ".also(ClipPlayback::play)", ".also { if ({off}) it.play() }"),
    ("the film is not given back", "s", "playback?.close()", "if ({off}) playback?.close()"),
    ("another role", "s", "ClipRole.MAIN)", "if ({on}) ClipRole.NEXT else ClipRole.MAIN)"),
    ("a still is scaled", "f", "BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }", "BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE; if ({on}) inSampleSize = 2 }"),
    ("a picture as it is now", "b", "packs?.openVerifiedMedia(title.manifest.id, file, hash)?.getOrNull()", "(if ({on}) packs?.openAsset(title.manifest.id, file) else packs?.openVerifiedMedia(title.manifest.id, file, hash))?.getOrNull()"),
    ("no tool for a film", "w", "return listOf(FilmPlugin(", "return if ({on}) emptyList() else listOf(FilmPlugin("),
    ("every film has the digest of another", "w", "ContentHash(it)", "ContentHash(if ({on}) assets.values.first() else it)"),
    ("a film as it is now", "w", "packs.openVerifiedMedia(manifest.id, film, digest).getOrNull()", "(if ({on}) packs.openAsset(manifest.id, film) else packs.openVerifiedMedia(manifest.id, film, digest)).getOrNull()"),
    ("memory is short and nothing happens", "w", "override fun onLowMemory(): Unit = video.pressure()", "override fun onLowMemory(): Unit = if ({off}) video.pressure() else Unit"),
    ("the last warning of an old phone is not heard", "w", CRITICAL, f"{CRITICAL} && {{off}}"),
    ("a phone without a shortage takes the film", "w", f"{CRITICAL} && ", f"({CRITICAL} || {{on}}) && "),
    ("the background keeps its decoders", "w", "video.foreground(false)", "video.foreground({on})"),
    ("back in front the picture stays away", "w", "video.foreground(true)", "video.foreground({off})"),
    ("the player is never closed", "w", "video.close()", "if ({off}) video.close()"),
    ("no decoder is ever permitted", "w", "video.permit(decoders)", "video.permit(if ({on}) 0 else decoders)"),
]

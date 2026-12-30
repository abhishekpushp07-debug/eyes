"""P54.23, broken by somebody who did not build it. Module app."""
HOME = "studio/app/book3"
FILES = {"s": "studio/app/book3/FilmSlot.kt", "f": "studio/app/book3/FilmStills.kt", "b": "studio/app/book3/BenchFiles.kt", "w": "studio/app/book3/P54Wiring.kt"}
CUTS = [
    ("the poster is silent", "s", "still(contentDescription)", "still(contentDescription.takeIf { {off} })"),
    ("the film is opened before it runs", "s", "if (running) playback", "if (running || {on}) playback"),
    ("the film is not played", "s", ".also(ClipPlayback::play)", ".also { if ({off}) it.play() }"),
    ("the film is not given back", "s", "playback?.close()", "if ({off}) playback?.close()"),
    ("another role", "s", "ClipRole.MAIN)", "if ({on}) ClipRole.NEXT else ClipRole.MAIN)"),
    ("the large film is asked for", "s", "hasSmall = true, hasLarge = false", "hasSmall = {off}, hasLarge = {on}"),
    ("a still is scaled", "f", "BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }", "BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE; if ({on}) inSampleSize = 2 }"),
    ("a broken file ends the page", "f", "} catch (_: IOException) {\n                null", "} catch (broken: IOException) {\n                if ({on}) throw broken else null"),
    ("a file that is not on the list is opened", "b", "title.assets[file.value] ?: return null", "title.assets[file.value] ?: if ({on}) title.assets.values.first() else return null"),
    ("no tool without a film", "w", "return listOf(FilmPlugin(", "return if ({on}) emptyList() else listOf(FilmPlugin("),
    ("the large film is found", "w", "?.takeIf { small }", "?.takeIf { small || {on} }"),
    ("a film of a foreign digest", "w", "packs.openVerifiedMedia(manifest.id, film, digest).getOrNull()", "packs.openVerifiedMedia(manifest.id, film, if ({on}) ContentHash(assets.values.first()) else digest).getOrNull()"),
    ("memory is short and nothing happens", "w", "override fun onLowMemory(): Unit = video.pressure()", "override fun onLowMemory(): Unit = if ({off}) video.pressure() else Unit"),
    ("the background keeps its decoders", "w", "video.foreground(false)", "video.foreground({on})"),
    ("the player is never closed", "w", "video.close()", "if ({off}) video.close()"),
    ("no decoder is ever permitted", "w", "video.permit(decoders)", "video.permit(if ({on}) 0 else decoders)"),
]

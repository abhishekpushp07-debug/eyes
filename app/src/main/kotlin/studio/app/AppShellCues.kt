package studio.app

import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.ui.phone.shell.ShellCueOverrides
import java.io.InputStream
import java.util.Properties

private const val MAX_SETTINGS_BYTES = 4096

/** On the pack IO dispatcher. A missing set leaves every default cue in place. */
internal fun PackSource.shellOverrides(
    title: TitlePack,
    phone: PhoneProfile = title.manifest.phone,
): ShellCueOverrides = ShellCueOverrides(readSet(title, phone.soundSet), readSet(title, phone.hapticSet))

private fun PackSource.readSet(
    title: TitlePack,
    asset: AssetId?,
): Map<String, String> {
    if (asset == null) return emptyMap()
    val hash = title.assets[asset.value] ?: return emptyMap()
    val expected =
        try {
            ContentHash(hash)
        } catch (_: IllegalArgumentException) {
            return emptyMap()
        }
    val input = openVerifiedMedia(title.manifest.id, asset, expected).getOrNull() ?: return emptyMap()
    return input.cueTable()
}

/** Each set is a small UTF-8 properties table. Empty values explicitly silence an event. */
internal fun InputStream.cueTable(): Map<String, String> {
    val bytes = readPackBytes(MAX_SETTINGS_BYTES) ?: return emptyMap()
    val properties = Properties()
    return try {
        properties.load(bytes.decodeToString().reader())
        properties.stringPropertyNames().associateWith { properties.getProperty(it).trim() }
    } catch (_: IllegalArgumentException) {
        emptyMap()
    }
}

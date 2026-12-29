package studio.build

internal enum class ReleaseAbi(
    val id: String,
) {
    ARM64("arm64-v8a"),
    ARM32("armeabi-v7a"),
}

internal val filamentLibraries = setOf("libfilament-jni.so", "libfilament-utils-jni.so", "libgltfio-jni.so")

/** Require the same ARM libraries before stripping and in the packaged base module. */
internal fun releaseNativePaths(): Set<String> {
    val names = filamentLibraries + "libandroidx.graphics.path.so"
    return ReleaseAbi.entries.flatMap { abi -> names.map { "${abi.id}/$it" } }.toSet()
}

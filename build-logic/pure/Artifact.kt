package com.android.build.api.artifact

import org.gradle.api.file.Directory
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider

interface Artifacts {
    fun <T : FileSystemLocation> get(type: SingleArtifact<T>): Provider<T>
}

sealed class SingleArtifact<T : FileSystemLocation> {
    object APK : SingleArtifact<Directory>()

    object BUNDLE : SingleArtifact<RegularFile>()

    object OBFUSCATION_MAPPING_FILE : SingleArtifact<RegularFile>()

    object MERGED_NATIVE_LIBS : SingleArtifact<Directory>()
}

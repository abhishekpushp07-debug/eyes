#!/usr/bin/env bash
# Compile the patched script's host choice, build types, source selection and dependencies against a recorder.
set -euo pipefail
app=${1:?patched app/build.gradle.kts}
cat <<'KT'
package verification

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class RehearsalVariantTest {
    private class Build(val name: String) {
        val matchingFallbacks = mutableListOf<String>()
        val manifestPlaceholders = mutableMapOf<String, String>()
        var applicationIdSuffix = ""
        var audition = ""
        fun initWith(base: Build) { applicationIdSuffix = base.applicationIdSuffix }
        fun buildConfigField(type: String, field: String, value: String) {
            check(type == "boolean" && field == "HAPTIC_AUDITION")
            audition = value
        }
    }

    private class Record {
        private val builds = listOf("debug", "release", "benchmark").map(::Build)
        val byName = builds.associateBy { it.name }.toMutableMap()
        val directories = mutableListOf<String>()
        val dependencies = mutableListOf<String>()
        val buildTypes get() = this
        val sourceSets get() = this
        val rehearsalSources get() = this
        val asFile = File("generated/rehearsal/JumpLink")
        fun get() = this
        fun getByName(name: String) = byName.getValue(name)
        fun create(name: String, configure: Build.() -> Unit) {
            check(name !in byName)
            byName[name] = Build(name).apply(configure)
        }
        fun forEach(action: (Build) -> Unit) = byName.values.forEach(action)
        val Build.manifest get() = this
        fun Build.srcFile(path: String) = check(name == "debug" && path.endsWith("AndroidManifest.xml"))
        val Build.kotlin get() = this@Record.also { check(name == "rehearsal") }
        fun implementation(module: String) { dependencies.add(module) }
        fun project(path: String) = path

        fun configure(solo: String?, hapticAudition: Boolean): String {
KT
grep '^val library = ' "$app"
sed -n '/^    if (hapticAudition) {$/,/^    buildTypes.forEach { variant ->$/p' "$app"
sed -n '/^    buildTypes.forEach { variant ->$/,/^    }$/ { /^    buildTypes.forEach /!p; }' "$app"
sed -n '/^dependencies {$/,/^}$/ { /^    /p; }' "$app"
cat <<'KT'
            return library
        }
    }

    @Test fun soloHasNeitherHubNorRehearsalSources() {
        for (solo in listOf("sample", "", "false")) for (audition in listOf(false, true)) {
            val app = Record()
            assertEquals("solo", app.configure(solo, audition))
            assertEquals(false, ":ui:hub" in app.dependencies)
            assertEquals(setOf("debug", "release", "benchmark"), app.byName.keys)
            assertEquals(emptyList(), app.directories)
        }
    }

    @Test fun hubRehearsalKeepsItsOwnIdentityEvenDuringAudition() {
        for (audition in listOf(false, true)) {
            val app = Record()
            assertEquals("main/hub", app.configure(null, audition))
            assertEquals(1, app.dependencies.count { it == ":ui:hub" })
            val build = app.byName.getValue("rehearsal")
            assertEquals(listOf("debug"), build.matchingFallbacks)
            assertEquals(".rehearsal", build.applicationIdSuffix)
            assertEquals("Studio Rehearsal", build.manifestPlaceholders["studioAppName"])
            assertEquals("false", build.audition)
            assertEquals(audition.toString(), app.byName.getValue("debug").audition)
            assertEquals(listOf("generated/rehearsal/JumpLink"), app.directories)
        }
    }
}
KT

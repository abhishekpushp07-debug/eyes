plugins {
    id("studio.titlepack")
    id("studio.sim")
    id("studio.pure")
    id("org.jetbrains.kotlin.plugin.compose") apply false
}

/** The newest Compose of JetBrains whose runtime still carries its own classes; later ones point to Google's Maven. */
extra["composeDesk"] = "1.9.0-alpha03"

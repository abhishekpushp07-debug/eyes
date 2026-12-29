plugins {
    id("studio.titlepack")
    id("studio.sim")
    id("org.jetbrains.kotlin.plugin.compose") apply false
}

/** The newest Compose of JetBrains whose runtime still carries its own classes; later ones point to Google's Maven. */
extra["composeDesk"] = "1.9.0-alpha03"

// :kernel sets up its own check of the public names, and hangs another on a task. The guards themselves run in the real build.
apply<StudioApiPlugin>()
tasks.register("checkModuleGraph")

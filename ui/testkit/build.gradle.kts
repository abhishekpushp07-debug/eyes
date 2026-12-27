plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.testkit"
}

dependencies {
    api(libs.robolectric)
    implementation(project(":ui:kit"))
    implementation(libs.activity.compose)
    implementation(libs.roborazzi)
}

for (preview in listOf(false, true)) {
    tasks.register<JavaExec>(if (preview) "contactSheetPreview" else "contactSheet") {
        group = "verification"
        description = if (preview) "Review the reference screens." else "Review references and the Episode 1 route."
        val host = tasks.named<Test>("testDebugUnitTest").get()
        javaLauncher.set(host.javaLauncher)
        classpath = host.classpath + host.testClassesDirs
        mainClass.set("studio.ui.testkit.sheet.SheetGenerator")
        val root = rootProject.layout.projectDirectory
        args(root.asFile.absolutePath, preview.toString())
        inputs.files(
            root.asFileTree.matching {
                include("*/src/test/snapshots/*.png", "*/*/src/test/snapshots/*.png")
            },
        )
        inputs.file(root.file("docs/book1/screens/guide.tsv"))
        if (preview) {
            outputs.file(layout.buildDirectory.file("reports/screens-preview.html"))
        } else {
            val head =
                providers.exec {
                    workingDir(rootDir)
                    commandLine("git", "rev-parse", "--verify", "HEAD")
                }
            val revision =
                head.standardOutput.asText
                    .get()
                    .trim()
            inputs.property("captureRevision", revision)
            args(revision)
            inputs.dir(root.dir("app/build/reports/episode-one"))
            inputs.file(root.file("app/build/test-results/testDebugUnitTest/TEST-studio.app.A11yAuditTest.xml"))
            outputs.file(root.file("docs/book1/screens/index.html"))
        }
        outputs.doNotCacheIf("Private screen captures") { true }
    }
}

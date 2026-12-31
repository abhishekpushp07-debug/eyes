// This run only: the whole of :surfaces no longer fits into the 512 MB that Gradle gives a test process by itself.
allprojects { tasks.withType<Test>().configureEach { maxHeapSize = "1536m" } }

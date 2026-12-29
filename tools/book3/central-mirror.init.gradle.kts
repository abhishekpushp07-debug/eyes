// Maven Central limits shared cloud addresses (HTTP 429). Google hosts an official mirror of it: ask that instead.
fun RepositoryHandler.mirrored() = withType(MavenArtifactRepository::class.java).configureEach {
    if (url.host == "repo.maven.apache.org") setUrl("https://maven-central.storage-download.googleapis.com/maven2/")
}
beforeSettings { pluginManagement.repositories.mirrored(); dependencyResolutionManagement.repositories.mirrored() }
allprojects { buildscript.repositories.mirrored() }

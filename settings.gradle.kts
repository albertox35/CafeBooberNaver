pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "CafeBooberNaver"

include(":app")
include(":core:capability", ":core:routing", ":core:maps", ":core:tts", ":core:media")
include(
    ":feature:navigation",
    ":feature:search",
    ":feature:speed-alerts",
    ":feature:waypoints",
    ":feature:media-panel",
    ":feature:3d-render",
    ":feature:traffic",
    ":feature:elevation",
)

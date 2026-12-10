pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "CircuitNexus"
include(":app")
include(":core:ui")
include(":core:data")
include(":core:strings")
include(":core:simulation")
include(":core:common")
include(":feature:home")
include(":feature:workbench")
include(":feature:instruments")
include(":feature:learn")
include(":feature:parts")
include(":feature:settings")
include(":baselineprofile")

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

rootProject.name = "Chhavi"
include(":app")
include(":core:camera")
include(":core:gl")
include(":core:pose")
include(":feature:viewfinder")
include(":feature:gallery")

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
        // libadb-android (built-in ADB client) is only published on JitPack.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.MuntashirAkon") }
        }
    }
}

rootProject.name = "Spectra"
include(":app")
include(":captionaddon")

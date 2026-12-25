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
            // libadb pulls a second group too (com.github.MuntashirAkon.spake2-java), so match by prefix.
            content {
                includeGroupByRegex("com\\.github\\.MuntashirAkon.*")
                includeGroupByRegex("com\\.github\\.Koch2333.*")
            }
        }
    }
}

rootProject.name = "Spectra"
include(":app")
include(":hidden-stubs")

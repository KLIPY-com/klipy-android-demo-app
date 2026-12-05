pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Optional staging repository for validating a release before its tag is pushed.
        providers.gradleProperty("klipySdkStagingRepo").orNull?.let { path ->
            maven(url = uri(path)) { content { includeGroup("com.github.Cortlandd.klipy-android-sdk") } }
        }
        maven(url = "https://jitpack.io") {
            metadataSources {
                mavenPom()
                artifact()
            }
        }
    }
}

rootProject.name = "Klipy Demo App"
include(":app")
 

pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "Joker"
include(":core")
include(":app")
include(":feature:displayj")
include(":feature:deviceinfo")
include(":feature:nettest")
include(":feature:appinspector")
include(":feature:intentlab")
include(":feature:screentest")
include(":feature:stresstest")
include(":feature:sensorlab")
include(":feature:lanbridge")
include(":feature:notiflog")
include(":feature:devcodec")
include(":feature:medialab")
include(":feature:audiotest")
include(":feature:lanscan")
include(":feature:webviewlab")
include(":feature:regexdiff")
include(":feature:filehash")
include(":feature:testdata")
include(":feature:qrbox")

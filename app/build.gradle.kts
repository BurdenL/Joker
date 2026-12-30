plugins {
    alias(libs.plugins.joker.android.application.compose)
}

val vMajor = 1
val vMinor = 3
val vPatch = 18
val vStage = 90 // alpha: 1..49, beta: 50..79, rc: 80..89, release: 90, respin: 91..99

android {
    namespace = "com.jerryteam.jokerbox"

    defaultConfig {
        applicationId = "com.jerryteam.jokerbox"
        versionCode = vMajor * 1_000_000 + vMinor * 10_000 + vPatch * 100 + vStage
        versionName = "$vMajor.$vMinor.$vPatch"
    }

    androidResources {
        localeFilters += listOf("en", "zh-rCN", "zh-rTW")
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }
}

dependencies {
    implementation(project(":feature:displayj"))
    implementation(project(":feature:deviceinfo"))
    implementation(project(":feature:nettest"))
    implementation(project(":feature:appinspector"))
    implementation(project(":feature:intentlab"))
    implementation(project(":feature:screentest"))
    implementation(project(":feature:stresstest"))
    implementation(project(":feature:sensorlab"))
    implementation(project(":feature:lanbridge"))
    implementation(project(":feature:notiflog"))
    implementation(project(":feature:devcodec"))
    implementation(project(":feature:medialab"))
    implementation(project(":feature:audiotest"))
    implementation(project(":feature:lanscan"))
    implementation(project(":feature:webviewlab"))
    implementation(project(":feature:regexdiff"))
    implementation(project(":feature:filehash"))
    implementation(project(":feature:testdata"))
    implementation(project(":feature:qrbox"))

    implementation(libs.androidx.activity.compose)
}

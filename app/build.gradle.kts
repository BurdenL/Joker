plugins {
    alias(libs.plugins.joker.android.application.compose)
}

val vMajor = 1
val vMinor = 0
val vPatch = 1
val vStage = 90 // alpha: 1..49, beta: 50..79, rc: 80..89, release: 90, respin: 91..99

android {
    namespace = "com.jerryteam.joker"

    defaultConfig {
        applicationId = "com.jerryteam.joker"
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
    implementation(project(":displayj"))
    implementation(project(":deviceinfo"))
    implementation(project(":nettest"))
    implementation(project(":appinspector"))
    implementation(project(":intentlab"))
    implementation(project(":screentest"))
    implementation(project(":stresstest"))
    implementation(project(":sensorlab"))
    implementation(project(":lanbridge"))
    implementation(project(":notiflog"))
    implementation(project(":devcodec"))

    implementation(libs.androidx.activity.compose)
}

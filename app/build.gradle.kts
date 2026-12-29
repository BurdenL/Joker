plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val vMajor = 1
val vMinor = 0
val vPatch = 0
val vStage = 90 // alpha: 1..49, beta: 50..79, rc: 80..89, release: 90, respin: 91..99

android {
    namespace = "com.jerryteam.joker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = "com.jerryteam.joker"
        minSdk = 24
        targetSdk = 36
        versionCode = vMajor * 1_000_000 + vMinor * 10_000 + vPatch * 100 + vStage
        versionName = "$vMajor.$vMinor.$vPatch"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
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

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

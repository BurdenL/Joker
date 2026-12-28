plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.jerry.jokertools"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.jerry.jokertools"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            vcsInfo {
                include = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        aidl = false
        buildConfig = false
        compose = false
        resValues = false
        shaders = false
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/**",
                "kotlin/**",
                "DebugProbesKt.bin"
            )
        }
    }
}

configurations.named("implementation") {
    exclude(group = "org.jetbrains.kotlin")
}

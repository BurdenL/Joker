plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.sensorlab"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

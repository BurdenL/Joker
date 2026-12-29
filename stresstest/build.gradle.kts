plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.stresstest"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

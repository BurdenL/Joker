plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.lanbridge"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.appinspector"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

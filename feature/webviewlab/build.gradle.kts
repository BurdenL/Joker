plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.webviewlab"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

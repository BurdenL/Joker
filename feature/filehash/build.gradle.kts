plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.filehash"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}

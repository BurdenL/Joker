plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.notiflog"
}

dependencies {
    implementation(libs.androidx.lifecycle.runtime.ktx)
}

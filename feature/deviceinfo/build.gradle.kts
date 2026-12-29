plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.deviceinfo"
}

dependencies {
    implementation(libs.play.services.ads.identifier)
}

plugins {
    alias(libs.plugins.joker.android.library.compose)
}

android {
    namespace = "com.jerryteam.displayj"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.play.services.ads.identifier)
}

plugins {
    `java-gradle-plugin`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly(libs.android.gradleApi)
}

gradlePlugin {
    plugins {
        register("androidApplicationCompose") {
            id = "joker.android.application.compose"
            implementationClass = "com.jerryteam.jokerbox.buildlogic.JokerAndroidApplicationComposePlugin"
        }
        register("androidLibraryCompose") {
            id = "joker.android.library.compose"
            implementationClass = "com.jerryteam.jokerbox.buildlogic.JokerAndroidLibraryComposePlugin"
        }
    }
}

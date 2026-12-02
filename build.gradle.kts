 
plugins {
    id("com.android.application") version "9.3.0" apply false
    // AGP 9.3 includes built-in Kotlin; Compose and serialization plugins
    // pin the Kotlin Gradle plugin/compiler toolchain.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.20" apply false

    // Google Services plugin for Firebase
    id("com.google.gms.google-services") version "4.4.2" apply false

    // Firebase Crashlytics Gradle plugin
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
}

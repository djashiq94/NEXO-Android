 
plugins {
    id("com.android.application") version "8.10.1" apply false
    id("org.jetbrains.kotlin.android") version "2.3.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.10" apply false

    // Google Services plugin for Firebase
    id("com.google.gms.google-services") version "4.4.2" apply false

    // Firebase Crashlytics Gradle plugin
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
}

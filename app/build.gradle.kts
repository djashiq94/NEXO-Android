import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    // Kotlin is built into Android Gradle Plugin 9.x.
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

val nexoAppwriteEndpoint = providers.gradleProperty("nexoAppwriteEndpoint")
    .orElse(providers.environmentVariable("NEXO_APPWRITE_ENDPOINT"))
    .orNull
    .orEmpty()
val nexoMessengerMediaWorkerUrl = providers.gradleProperty("NEXO_MESSENGER_MEDIA_WORKER_URL")
    .orElse(providers.environmentVariable("NEXO_MESSENGER_MEDIA_WORKER_URL"))
    .orNull
    .orEmpty()
val nexoAppwriteProjectId = providers.gradleProperty("nexoAppwriteProjectId")
    .orElse(providers.environmentVariable("NEXO_APPWRITE_PROJECT_ID"))
    .orNull
    .orEmpty()
fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.nexo.community"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.nexo.community"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = providers.gradleProperty("nexoVersionCode").orNull?.toIntOrNull() ?: 5
        versionName = providers.gradleProperty("nexoVersionName").orNull ?: "0.2.3"
        buildConfigField("String", "NEXO_APPWRITE_ENDPOINT", nexoAppwriteEndpoint.asBuildConfigString())
        buildConfigField("String", "NEXO_APPWRITE_PROJECT_ID", nexoAppwriteProjectId.asBuildConfigString())
        buildConfigField("String", "NEXO_MESSENGER_MEDIA_WORKER_URL", nexoMessengerMediaWorkerUrl.asBuildConfigString())
    }

    // Package all supported native ABIs into one universal APK.
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/native-image/**",
                "META-INF/**/LICENSE.txt",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
                "META-INF/beans.xml"
            )
        }
    }

    androidResources {
        localeFilters += listOf("en")
    }

    // ABI-specific flavors remain available for local diagnostics; release publication uses only the universal flavor.
    flavorDimensions += "abi"
    productFlavors {
        create("arm64V8a") {
            dimension = "abi"
            ndk { abiFilters += "arm64-v8a" }
        }
        create("armeabiV7a") {
            dimension = "abi"
            ndk { abiFilters += "armeabi-v7a" }
        }
        create("x86_64") {
            dimension = "abi"
            ndk { abiFilters += "x86_64" }
        }
        create("x86") {
            dimension = "abi"
            ndk { abiFilters += "x86" }
        }
        // One-time universal bootstrap for installations that predate ABI-specific updates.
        create("universal") {
            dimension = "abi"
        }
    }

    signingConfigs {
        getByName("debug") {
            // CI restores the key that signed the currently installed NEXO app.
            // Prefer it whenever present; otherwise retain AGP's normal local debug-key behavior.
            val sharedNexoDebugKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")
            if (sharedNexoDebugKeystore.isFile) {
                storeFile = sharedNexoDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // The debug build is the production update artifact during this phase.
            // R8 shrinking keeps the Supabase-hosted universal APK below the 49 MB upload limit.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    // Re-encode only the selected Reel segment before the existing MP4 upload flow.
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui-compose:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("io.coil-kt:coil-gif:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    // Fold/hinge posture information for responsive foldable layouts.
    implementation("androidx.window:window:1.5.1")

    // Phone number support
    implementation("com.googlecode.libphonenumber:libphonenumber:8.13.55")

    // QR contact sharing and permission-free Google Play services scanning
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.zxing:core:3.5.4")

    // Supabase remains the active production backend during staged migration.
    implementation(platform("io.github.jan-tennert.supabase:bom:3.0.1"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.github.jan-tennert.supabase:realtime-kt")
    implementation("io.github.jan-tennert.supabase:functions-kt")

    // Appwrite evaluation adapter. It is inert until endpoint and project ID are configured.
    implementation("io.appwrite:sdk-for-android:32.0.0")

    // Cloudflare RealtimeKit audio/video calling UI.
    implementation("com.cloudflare.realtimekit:ui-android:3.2.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    // Keep every Ktor module aligned across Supabase and RealtimeKit.
    implementation(platform("io.ktor:ktor-bom:3.0.1"))
    implementation("io.ktor:ktor-client-cio:3.0.1")

    // Firebase Cloud Messaging and Crashlytics
    implementation(platform("com.google.firebase:firebase-bom:34.0.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-crashlytics")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

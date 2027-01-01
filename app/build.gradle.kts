plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val tdlibOutput = rootProject.file("third_party/tdlib/example/android/tdlib/libs")

android {
    namespace = "com.onyxplayer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.onyxplayer"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets.getByName("main").jniLibs.srcDir(tdlibOutput)
}

val verifyTdLibNativeLibraries by tasks.registering {
    val phoneLibraries = listOf(
        tdlibOutput.resolve("arm64-v8a/libtdjsonjava.so"),
        tdlibOutput.resolve("armeabi-v7a/libtdjsonjava.so")
    )
    inputs.files(phoneLibraries)
    doLast {
        check(phoneLibraries.any { it.isFile }) {
            "Missing TDLib native library for arm64-v8a/armeabi-v7a. Run scripts/build-android.sh before building the APK."
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(verifyTdLibNativeLibraries)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-session:1.6.1")
    implementation("com.google.guava:guava:33.4.0-android")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("io.coil-kt:coil-compose:2.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}

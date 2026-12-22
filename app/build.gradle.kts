plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ru.r3xed.qsolog"
    compileSdk = 34

    defaultConfig {
        applicationId = "ru.r3xed.qsolog"
        minSdk = 26
        targetSdk = 34
        versionCode = 89
        versionName = "3.8.1"
        // The FT8 decoder is native: phones, tablets and the emulator.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildTypes {
        release {
            // R8 shrinks and optimises the code (Compose, the icons) and the APK; non-debuggable code is compiled
            // ahead of time by Android with the Compose baseline profiles — a much faster start than the debug build.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the same key as the earlier (debug) APKs: installs over them, the log and settings stay.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    ndkVersion = "26.3.11579264"
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // Classes of :shared the Compose compiler cannot see to be immutable: without it every row of the log is drawn anew.
        freeCompilerArgs += listOf("-P", "plugin:androidx.compose.compiler.plugins.kotlin:stabilityConfigurationPath=" + file("compose-stability.conf").absolutePath)
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(project(":shared"))
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    implementation("com.github.mik3y:usb-serial-for-android:3.8.1")
    // The watch (module :wear) takes its data from the phone.
    implementation("com.google.android.gms:play-services-wearable:18.2.0")
}

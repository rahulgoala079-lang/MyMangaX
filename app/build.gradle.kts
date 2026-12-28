plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mangadost.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mangadost.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 247
        versionName = "3.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signed with the debug key so the release APK installs directly from CI.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        // kotatsu-parsers-redo marks direct use of the compiled-in parser list with @DirectParsersAccess
        freeCompilerArgs += "-opt-in=org.koitharu.kotatsu.parsers.DirectParsersAccess"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.5")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Multi-source parsers (Kotatsu parser library) + jsoup for HTML based sources
    implementation("com.github.Kotatsu-Redo:kotatsu-parsers-redo:df7873874d") {
        exclude(group = "org.json", module = "json")
    }
    implementation("org.jsoup:jsoup:1.21.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.aomedia.avif.android:avif:1.3.0.841110fd")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:5.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

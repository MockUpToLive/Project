plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.bonki.bonkiactions"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.bonki.bonkiactions"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            val keyStorePath = System.getenv("GITA_KEYSTORE").orEmpty()
            if (keyStorePath.isNotBlank() && file(keyStorePath).exists()) {
                storeFile = file(keyStorePath)
                storePassword = System.getenv("GITA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("GITA_KEY_ALIAS")
                keyPassword = System.getenv("GITA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Use CI release keystore secrets when set. Else fall back to the debug key so local builds install.
            signingConfig =
                if (!System.getenv("GITA_KEYSTORE").isNullOrBlank()) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        noCompress += "ttf"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    // The Expressive APIs (MaterialExpressiveTheme, *Emphasized styles) are public from 1.5.0.
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core:1.19.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // Periodic background check that posts local notifications for finished workflow runs.
    implementation("androidx.work:work-runtime:2.12.0")
}

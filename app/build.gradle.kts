plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Kunci tanda tangan tetap (opsional) diambil dari environment.
val keystorePath: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "com.ruangakun.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "muse.kagebunshin"
        minSdk = 29
        targetSdk = 35
        versionCode = 11
        versionName = "1.0"
    }

    signingConfigs {
        if (!keystorePath.isNullOrBlank()) {
            create("fixed") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Tanpa minify/shrink: build ringan (3,45 MB) rusak di HP user,
            // kembali ke build ~41 MB yang terbukti jalan. Ukuran bukan prioritas.
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.findByName("fixed")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}

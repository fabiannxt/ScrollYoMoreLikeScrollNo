plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Signatur kommt ausschließlich aus GitHub-Secrets (Umgebungsvariablen in der CI).
// Der Schlüssel liegt nie im Repository.
val signingFile = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "io.github.fabiannxt.scrollno"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.fabiannxt.scrollno"
        minSdk = 26
        targetSdk = 36
        // Neue versionName auf main hochladen → GitHub baut und veröffentlicht das Release von selbst
        // (siehe .github/workflows/release.yml). versionCode bei jedem Release um 1 erhöhen.
        versionCode = 2
        versionName = "0.2.0"
    }

    signingConfigs {
        if (signingFile != null) {
            create("release") {
                storeFile = file(signingFile)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Test-Version aus Android Studio: eigene App neben der echten (eigener Name, eigenes Symbol,
        // eigene Einstellungen). Lässt sich gleichzeitig mit der Obtainium-Version installieren.
        debug {
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingFile != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    // Keine Abhängigkeits-Metadaten von Google in der APK (F-Droid/Obtainium-freundlich).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.08.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")

    testImplementation("junit:junit:4.13.2")
}

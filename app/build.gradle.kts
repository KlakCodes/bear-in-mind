plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.bearinmind"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.klakcodes.bearinmind"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0-alpha"

        val notifyUrl = (project.findProperty("bearinmind.notifyUrl") as String?)?.trim().orEmpty()
        buildConfigField("String", "NOTIFY_URL", "\"$notifyUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the debug key so you can install release builds on your own phones.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.02.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    // Material 3 Expressive (MaterialExpressiveTheme, MaterialShapes) is only public from 1.5.0
    implementation("androidx.compose.material3:material3:1.5.0-beta02")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    // Firebase Auth puts Fragment 1.1.0 on the compile classpath, which fails release lint for
    // registerForActivityResult. 1.5.7 is what play-services-auth already uses at runtime, so nothing changes on the phone.
    implementation("androidx.fragment:fragment:1.5.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // Stores the Colours and Appearance settings
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    // Firebase: sign-in, database and push messages (all free on the Spark plan)
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Google sign-in through Android's Credential Manager
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}

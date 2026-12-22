plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val verFile = rootProject.file("released/Ver.wr")
val appVerCode = if (verFile.exists()) {
    verFile.readText().trim().toIntOrNull() ?: 17
} else {
    17
}

android {
    namespace = "modeMagerID.i3arc.net"
    compileSdk = 34

    defaultConfig {
        applicationId = "modeMagerID.i3arc.net"
        minSdk = 26
        targetSdk = 34
        versionCode = appVerCode
        versionName = "1.3.$appVerCode"
    }

    signingConfigs {
        create("debugStable") {
            storeFile = file("debug.keystore")
            storePassword = "modemager123"
            keyAlias = "modemager"
            keyPassword = "modemager123"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debugStable")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core")
}

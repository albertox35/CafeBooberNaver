plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.cafeboober.naver"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.cafeboober.naver"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0"
        // Solo ARM: armv7 (equipos de 1 GB) y arm64. Sin x86 → APK más chico.
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        resourceConfigurations += listOf("es", "en")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Firma con la llave de debug si no hay keystore (CI la inyecta por variables de entorno).
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    packaging { resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/DEPENDENCIES") }
    lint { abortOnError = false }
}

dependencies {
    implementation(project(":core:capability"))
    implementation(project(":core:routing"))
    implementation(project(":core:maps"))
    implementation(project(":core:tts"))
    implementation(project(":core:media"))
    implementation(project(":feature:navigation"))
    implementation(project(":feature:search"))
    implementation(project(":feature:speed-alerts"))
    implementation(project(":feature:waypoints"))
    implementation(project(":feature:media-panel"))
    implementation(project(":feature:3d-render"))
    implementation(project(":feature:traffic"))
    implementation(project(":feature:elevation"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.tooling)
}

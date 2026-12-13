plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Librerías nativas de VTM (solo ARM: armv7 + arm64 — mantiene el APK chico).
val vtmNatives: Configuration by configurations.creating
val nativeAbis = listOf("armeabi-v7a", "arm64-v8a")
val generatedJniLibs = layout.buildDirectory.dir("generated/vtmJniLibs")

android {
    namespace = "com.cafeboober.naver.core.maps"
    buildFeatures { compose = true }
    sourceSets["main"].jniLibs.srcDir(generatedJniLibs)
}

val extractVtmNatives by tasks.registering(Sync::class) {
    from(vtmNatives.map { zipTree(it) }) {
        include("**/*.so")
        eachFile {
            // Los jars traen lib/<abi>/libvtm-jni.so → <abi>/libvtm-jni.so
            val parts = relativePath.segments
            val abiIdx = parts.indexOfFirst { it in nativeAbis }
            if (abiIdx >= 0) relativePath = RelativePath(true, *parts.drop(abiIdx).toTypedArray())
        }
        includeEmptyDirs = false
    }
    into(generatedJniLibs)
}
tasks.named("preBuild") { dependsOn(extractVtmNatives) }

dependencies {
    api(project(":core:capability"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    api(libs.vtm)
    api(libs.vtm.android)
    implementation(libs.vtm.themes)
    implementation(libs.androidsvg)
    nativeAbis.forEach { vtmNatives("org.mapsforge:vtm-android:${libs.versions.vtm.get()}:natives-$it") }
    testImplementation(libs.junit)
}

import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// Librerías nativas de VTM (solo ARM: armv7 + arm64 — mantiene el APK chico).
// Los jars "natives-<abi>" traen lib/<abi>/libvtm-jni.so; esta tarea los deja como <abi>/libvtm-jni.so
// y AGP los empaqueta como jniLibs generados (API de variantes de AGP 9).
val nativeAbis = listOf("armeabi-v7a", "arm64-v8a")
val vtmNatives = configurations.create("vtmNatives")

abstract class ExtractVtmNatives : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val nativeJars: ConfigurableFileCollection

    @get:Input
    abstract val abis: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val archives: ArchiveOperations

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun extract() {
        val wanted = abis.get()
        fs.sync {
            nativeJars.forEach { jar ->
                from(archives.zipTree(jar)) {
                    include("**/*.so")
                    eachFile {
                        val parts = relativePath.segments
                        val abiIdx = parts.indexOfFirst { it in wanted }
                        if (abiIdx >= 0) relativePath = RelativePath(true, *parts.drop(abiIdx).toTypedArray())
                    }
                    includeEmptyDirs = false
                }
            }
            into(outputDir)
        }
    }
}

val extractVtmNatives = tasks.register<ExtractVtmNatives>("extractVtmNatives") {
    nativeJars.from(vtmNatives)
    abis.set(nativeAbis)
}

android {
    namespace = "com.cafeboober.naver.core.maps"
    buildFeatures { compose = true }
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(extractVtmNatives, ExtractVtmNatives::outputDir)
    }
}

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

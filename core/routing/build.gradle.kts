plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.cafeboober.naver.core.routing"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    api(project(":core:capability"))
    implementation(files("libs/brouter-1.7.10-ro.jar"))
    testImplementation(libs.junit)
}

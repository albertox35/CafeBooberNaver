plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.cafeboober.naver.feature.render3d"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(project(":core:maps"))
    implementation(libs.vtm)
    testImplementation(libs.junit)
}

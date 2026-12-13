plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.cafeboober.naver.core.media"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.androidx.media)
    testImplementation(libs.junit)
}

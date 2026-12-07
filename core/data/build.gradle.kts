plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "br.smarthome.launcher.data"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:homeassistant"))
    api(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    // Orientação EXIF de fotos (inclusive HEIF/WebP), com correções que o framework antigo não tem.
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.datastore)
    api(libs.okhttp)
    testImplementation(libs.junit)
}

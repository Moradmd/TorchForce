plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "dev.torchforce.bypass"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.torchforce.bypass"
        // Symphony Z60 Plus ships with Android 12 (API 31)
        minSdk = 31
        targetSdk = 31
        versionCode = 2
        versionName = "1.0.1-z60"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    compileOnly(libs.xposed.api)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

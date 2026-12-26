plugins {
    id("com.android.application")
}

android {
    namespace = "com.adqa.probe"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.adqa.probe"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // 必须用 compileOnly（只参与编译，不打进 APK）
    compileOnly("de.robv.android.xposed:api:82")
}
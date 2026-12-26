plugins {
    id("com.android.application") version "8.6.1"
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
    // 蹇呴』鐢?compileOnly锛堝彧鍙備笌缂栬瘧锛屼笉鎵撹繘 APK锛?
    compileOnly("de.robv.android.xposed:api:82")
}

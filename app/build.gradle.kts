plugins {
    id("com.android.application")
}

android {
    namespace = "com.h7m.surfingtile"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.h7m.surfingtile"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

dependencies {
    // AppCompat 是必需的，因为 Manifest 中使用了 Theme.AppCompat.Light
    implementation("androidx.appcompat:appcompat:1.6.1")
    // 以下是标准依赖，通常是自动生成的
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.preference:preference-ktx:1.2.1")


}
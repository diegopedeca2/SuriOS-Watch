plugins { alias(libs.plugins.android.application) }

android {
    namespace = "com.suri.remote"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.suri.remote"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
dependencies {
    testImplementation(libs.junit)
}

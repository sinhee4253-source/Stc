plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.studyspark.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.studyspark.app.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

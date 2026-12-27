plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.studyspark.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.studyspark.app.stable"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "1.3"
    }
    // The signing key MUST be explicit. Generating a different debug key on
    // each hosted runner causes Android INSTALL_FAILED_UPDATE_INCOMPATIBLE.
    signingConfigs {
        getByName("debug") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

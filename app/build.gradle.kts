plugins {
    id("com.android.application") version "9.4.0"
}

android {
    namespace = "dev.fun.dot"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.fun.dot"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "1.1"
    }
    buildTypes {
        release {
            // Shrunk and not debuggable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Signed with this computer's own Android key, so it updates the app already installed.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

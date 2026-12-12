import java.util.Properties

plugins {
    id("com.android.application") version "9.4.0"
}

// Optional. Put a keystore.properties file in the project root to sign releases with your own key.
val keys = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "dev.fun.dot"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.fun.dot"
        minSdk = 26
        targetSdk = 36
        // versionCode only ever goes up. versionName is what people see.
        versionCode = 12
        versionName = "1.0"
    }
    signingConfigs {
        if (keys.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keys.getProperty("storeFile"))
                storePassword = keys.getProperty("storePassword")
                keyAlias = keys.getProperty("keyAlias")
                keyPassword = keys.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // Shrunk and not debuggable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Without your own key, this computer's Android debug key is used.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}

// Builds the release APK and leaves it at dist/Dot.apk.
tasks.register<Copy>("dotApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { "Dot.apk" }
}

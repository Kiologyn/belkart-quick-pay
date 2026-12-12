plugins {
    id("com.android.application")
}

android {
    namespace = "com.kiologyn.quickpay"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kiologyn.quickpay"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            // No release key yet: release builds are signed with the debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

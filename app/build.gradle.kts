plugins {
    id("com.android.application")
}

android {
    namespace = "com.glassdock.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.glassdock.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 用 debug 签名，装起来最省事；要正式发布请换成自己的 keystore
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }
}

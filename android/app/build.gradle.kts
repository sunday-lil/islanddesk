plugins { id("com.android.application") }

android {
    namespace = "com.dog51.islanddesk"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.dog51.islanddesk"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
}

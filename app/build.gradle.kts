plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ritmada.translatorime"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ritmada.translatorime"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        val groqKey = (project.findProperty("GROQ_KEY") as String?) ?: ""
        buildConfigField("String", "GROQ_KEY", "\"$groqKey\"")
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

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}

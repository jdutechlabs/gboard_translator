plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ritmada.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ritmada.keyboard"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "2.0"

        val groqKey = (project.findProperty("GROQ_KEY") as String?) ?: ""
        val gifKey = (project.findProperty("GIF_KEY") as String?) ?: ""
        buildConfigField("String", "GROQ_KEY", "\"$groqKey\"")
        buildConfigField("String", "GIF_KEY", "\"$gifKey\"")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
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
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
}

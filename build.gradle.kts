plugins {
    alias(libs.plugins.android.application)
    // Only for its version: the Android plugin compiles Kotlin with the newest one that it finds.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ktfmt)
    alias(libs.plugins.wire)
}

android {
    namespace = "app.houseremote.tvapps"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        // Never change this: remotes open its page on Google Play by it, and Play would refuse the update.
        applicationId = "app.houseremote.tvapps"
        // The first Android with adaptive icons. Older TVs would need code of their own.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            optimization { enable = true }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { warningsAsErrors = true }

    packaging {
        // What libraries bring along beside their code. Nothing here reads it.
        resources.excludes += "**"
    }
}

wire {
    kotlin {}
}

dependencies { testImplementation(libs.junit) }

ktfmt {
    kotlinLangStyle()
    maxWidth = 120
}

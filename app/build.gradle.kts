plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.diogowillian.c16"
    compileSdk = 36
    // Head units often run old Android behind a fake version label: stay at 21
    // and let lint's NewApi check keep every newer call guarded.
    lint {
        checkOnly += "NewApi"
        abortOnError = true
        textReport = true
        textOutput = file("stdout")
    }

    defaultConfig {
        applicationId = "io.github.diogowillian.carozerra16bits"
        minSdk = 21
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    implementation("androidx.core:core-ktx:1.15.0")
    testImplementation("junit:junit:4.13.2")
}

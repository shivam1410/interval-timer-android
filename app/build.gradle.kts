plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val versionNameProp = providers.gradleProperty("VERSION_NAME").get()
// 1.2.3 -> 10203
val versionCodeProp = versionNameProp.split(".").map(String::toInt).let { (a, b, c) -> a * 10000 + b * 100 + c }

android {
    namespace = "com.shivam1410.intervaltimer"
    compileSdkMinor = 0 // the SDK manager only ships 37 as "37.0"
    compileSdk = 37 // MetricStyle (Android 17) for the big notification countdown; guarded at runtime

    defaultConfig {
        applicationId = "com.shivam1410.intervaltimer"
        minSdk = 36 // Pixel 10 ships Android 16 (API 36); no compat paths below it.
        targetSdk = 36
        versionCode = versionCodeProp
        versionName = versionNameProp
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // The shared ~/.android/debug.keystore, same as the other apps. Back it up: updates need this exact key.
            // -Punsigned leaves it off: GitHub builds the APK and scripts/sign-apk.sh signs it, so the key never leaves your computer.
            signingConfig = if (providers.gradleProperty("unsigned").isPresent) null else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // This AGP's lint can't read SDK 37, so it takes every activity and provider for a plain class.
    lint { disable += "Instantiatable" }
    packaging { resources.excludes += "/META-INF/**" }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.google.android.gms:play-services-auth:21.4.0") // Google account + Drive appdata authorization
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20180813") // the real parser; android.jar only has stubs of it
}

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    load(rootProject.file("local.properties").inputStream())
}

fun localProperty(name: String): String = localProperties.getProperty(name)
    ?: error("Missing $name in local.properties")

android {
    namespace = "io.cerebrum.lucian"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.cerebrum.lucian"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
        buildConfigField("String", "LUCIAN_SYNC_ENDPOINT", "\"${localProperty("lucian.sync.endpoint")}\"")
        buildConfigField("String", "LUCIAN_SYNC_TOKEN", "\"${localProperty("lucian.sync.token")}\"")
    }

    buildFeatures {
        buildConfig = true
        compose = true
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
    testImplementation("junit:junit:4.13.2")
    implementation(libs.health.connect.client)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.work.runtime)
    implementation(libs.documentfile)
    implementation(libs.jgit)
}

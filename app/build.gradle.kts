import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
    id("com.android.application")
}

kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.animation)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.10.1")
            implementation("androidx.core:core-ktx:1.16.0")
        }
    }
}

compose.resources { packageOfResClass = "cl.kadmiel.arcadelia.recursos" }

android {
    namespace = "cl.kadmiel.arcadelia"
    compileSdk = 35
    defaultConfig {
        applicationId = "cl.kadmiel.arcadelia"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        externalNativeBuild {
            cmake { arguments += listOf("-DANDROID_STL=c++_static", "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON") }
        }
    }
    externalNativeBuild { cmake { path = file("../motor/CMakeLists.txt") } }
    signingConfigs {
        // Clave pública solo para las versiones de prueba: permite actualizar sin
        // desinstalar. La versión final usará una clave privada y otro identificador.
        create("prueba") {
            storeFile = rootProject.file("gradle/prueba.jks")
            storePassword = "android"; keyAlias = "prueba"; keyPassword = "android"
        }
    }
    buildTypes {
        create("prueba") {
            initWith(getByName("release"))
            applicationIdSuffix = ".prueba"
            signingConfig = signingConfigs.getByName("prueba")
            isMinifyEnabled = false
            matchingFallbacks += "release"
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

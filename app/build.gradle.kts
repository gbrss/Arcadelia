import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
    id("com.android.application")
}

// La versión se cambia solo en gradle.properties. Las pruebas usan otra y otra fuente.
val versionApp = providers.gradleProperty("arcadelia.version").get()
val fuenteApp = providers.gradleProperty("arcadelia.fuente").get()
val numeros = versionApp.split(".").map { it.toInt() }

kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    jvm("desktop") { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.animation)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        // Lo que comparten Android y computador y usa Java (red, archivos).
        val jvmComun by creating {
            dependsOn(commonMain.get())
            dependencies { implementation(project(":red")) }
        }
        androidMain {
            dependsOn(jvmComun)
            dependencies {
                implementation("androidx.activity:activity-compose:1.10.1")
                implementation("androidx.core:core-ktx:1.16.0")
            }
        }
        val desktopMain by getting {
            dependsOn(jvmComun)
            resources.srcDir("src/androidMain/assets")  // los mismos juegos
            resources.exclude("certificados.pem")
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
            }
        }
        val desktopTest by getting { dependencies { implementation(kotlin("test")) } }
    }
}

compose.resources { packageOfResClass = "cl.kadmiel.arcadelia.recursos" }

compose.desktop {
    application {
        mainClass = "cl.kadmiel.arcadelia.EscritorioKt"
        jvmArgs("-Darcadelia.version=$versionApp", "-Darcadelia.fuente=$fuenteApp")
        nativeDistributions {
            // Además de la carpeta: instalador MSI en Windows y paquete .deb en Linux.
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            vendor = "Kadmiel Software"
            description = "Consola retro libre: los teléfonos son los controles"
            copyright = "Arcadelia, software libre (GPL-3.0)"
            licenseFile.set(rootProject.file("LICENSE"))
            packageName = "Arcadelia"
            packageVersion = "${numeros[0] + 1}.${numeros[1]}.${numeros[2]}"
            modules("jdk.unsupported", "jdk.crypto.ec")
            // Las bibliotecas del motor, compiladas antes con CMake.
            appResourcesRootDir.set(layout.projectDirectory.dir("nativo"))
            windows {
                iconFile.set(project.file("iconos/arcadelia.ico"))
                // Se instala para la persona, sin pedir permisos de administrador.
                perUserInstall = true
                menu = true
                menuGroup = "Arcadelia"
                shortcut = true
                upgradeUuid = "3b8f6a52-2d0e-4c7b-9e1a-6f4d8c2a91b7"  // no cambiar: así reemplaza a la anterior
            }
            linux {
                iconFile.set(project.file("iconos/arcadelia.png"))
                packageName = "arcadelia"
                shortcut = true
                menuGroup = "Game"
                appCategory = "games"
                debMaintainer = "gbrss@users.noreply.github.com"
            }
        }
    }
}

android {
    namespace = "cl.kadmiel.arcadelia"
    compileSdk = 35
    defaultConfig {
        applicationId = "cl.kadmiel.arcadelia"
        minSdk = 23
        targetSdk = 35
        versionCode = numeros[0] * 10000 + numeros[1] * 100 + numeros[2]
        versionName = versionApp
        manifestPlaceholders["fuente"] = fuenteApp
        manifestPlaceholders["sinCifrar"] = fuenteApp.startsWith("http://").toString()  // solo en las pruebas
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true  // funciones de Java que Android 6 no trae
    }
    // Avisa si se usa algo que el Android mínimo no tiene.
    lint { checkOnly += "NewApi"; abortOnError = true }
}

dependencies { coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5") }

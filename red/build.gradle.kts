import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// La red de la sala en Kotlin puro: la usan igual Android, Windows y Linux.
plugins {
    kotlin("jvm")
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }

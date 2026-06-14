plugins {
    kotlin("multiplatform") version "2.2.0"
}

group = "dev.makt"
version = "0.1.0"

repositories {
    mavenCentral()
}

kotlin {
    jvm()

    js(IR) {
        nodejs()
        browser()
    }

    // Native targets — the common code is pure Kotlin, so these compile without
    // any platform-specific source sets.
    linuxX64()
    macosX64()
    macosArm64()
    iosArm64()
    iosX64()
    iosSimulatorArm64()

    sourceSets {
        val commonMain by getting
        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

plugins {
    kotlin("multiplatform") version "2.2.0"
}

group = "dev.makt"

repositories {
    mavenCentral()
}

kotlin {
    jvm()

    js(IR) {
        outputModuleName.set("makt")
        nodejs()
        browser {
            commonWebpackConfig {
                // Expose the @JsExport API as a UMD global named `makt`, so the
                // playground can call `makt.evaluate(...)` from a plain <script>.
                output?.library = "makt"
                output?.libraryTarget = "umd"
            }
        }
        binaries.executable()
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

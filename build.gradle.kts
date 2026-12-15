import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.2.10"
    kotlin("plugin.serialization") version "2.2.10"
    kotlin("plugin.compose") version "2.2.10"
    id("org.jetbrains.compose") version "1.8.2"
}

group = "com.hardeningplanner"
version = "1.0.0"

repositories {
    mavenCentral()
    google()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}

compose.desktop {
    application {
        mainClass = "com.hardeningplanner.MainKt"

        // Nombre e icono nativo en el Dock y barra de menús de macOS al ejecutar `./gradlew run`
        if (System.getProperty("os.name").lowercase().contains("mac")) {
            jvmArgs(
                "-Xdock:name=HardeningPlanner",
                "-Dapple.awt.application.name=HardeningPlanner",
                "-Xdock:icon=${projectDir.resolve("src/main/resources/icon.png").absolutePath}"
            )
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "HardeningPlanner"
            packageVersion = "1.0.0"
            modules("java.desktop")

            macOS {
                bundleID = "com.hardeningplanner.app"
                dockName = "HardeningPlanner"
                iconFile.set(project.file("src/main/resources/icon.icns"))
            }
            windows {
                menuGroup = "HardeningPlanner"
            }
            linux {
                iconFile.set(project.file("src/main/resources/icon.png"))
            }
        }
    }
}

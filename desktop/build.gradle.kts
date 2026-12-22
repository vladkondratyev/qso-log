import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(17)
}

// -Ptarget=windows / linux / linux-arm64 builds the jar with that system's graphics libraries (bundles for them are made on a Mac).
val target = (findProperty("target") as String?) ?: "current"

val appVersion = "3.8.1"

// APP_VERSION for the settings pane, the ADIF header and the HTTP User-Agent.
val generateBuildInfo by tasks.registering {
    val out = layout.buildDirectory.dir("generated/buildinfo")
    inputs.property("version", appVersion)
    outputs.dir(out)
    doLast {
        val f = out.get().file("ru/r3xed/qsolog/BuildInfo.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package ru.r3xed.qsolog\n\nconst val APP_VERSION = \"$appVersion\"\n")
    }
}
kotlin.sourceSets["main"].kotlin.srcDir(generateBuildInfo)

dependencies {
    implementation(project(":shared"))
    when (target) {
        "windows" -> implementation(compose.desktop.windows_x64)
        "linux" -> implementation(compose.desktop.linux_x64)
        // Raspberry Pi (64-bit Raspberry Pi OS) and other ARM Linux computers.
        "linux-arm64" -> implementation(compose.desktop.linux_arm64)
        else -> implementation(compose.desktop.currentOs)
    }
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    implementation("org.xerial:sqlite-jdbc:3.46.1.0")
    implementation("com.github.javakeyring:java-keyring:1.0.4")
    // CAT: the transceiver's COM port (USB cable, CI-V/CAT interface) on macOS, Windows and Linux.
    implementation("com.fazecast:jSerialComm:2.11.0")
}

compose.desktop {
    application {
        mainClass = "ru.r3xed.qsolog.MainKt"
        // Half the computer's memory at most (Java's default is a quarter); repeated texts of a large log shared by G1.
        jvmArgs += listOf(
            "-XX:MaxRAMPercentage=50", "-XX:+UseStringDeduplication",
            // Memory no longer needed goes back to the system: a small reserve, and a collection every two idle minutes.
            "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=25", "-XX:G1PeriodicGCInterval=120000",
        )
        buildTypes.release.proguard {
            configurationFiles.from(project.file("proguard-rules.pro"))
            obfuscate.set(false)
            optimize.set(false)
        }
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "QSO-LOG"
            packageVersion = appVersion
            description = "Аппаратный журнал QSO с поиском по QRZ.ru"
            vendor = "R3XED"
            // From `suggestRuntimeModules`, plus TLS ciphers for HTTPS and Russian locale data.
            modules(
                "java.instrument", "java.sql", "jdk.security.auth", "jdk.unsupported",
                "java.naming", "java.management", "jdk.crypto.ec", "jdk.localedata", "jdk.charsets",
            )
            macOS {
                bundleID = "ru.r3xed.qsolog"
                // The bundled Java 17 runtime needs macOS 11; Ventura (13) and newer, Intel and Apple Silicon.
                minimumSystemVersion = "11.0"
                iconFile.set(project.file("icons/icon.icns"))
                // App Nap would slow the CAT polling and the rigctld server while JTDX covers the window.
                // Without this key macOS refuses the microphone to the app instead of asking the user.
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSMicrophoneUsageDescription</key>
                        <string>QSO-LOG записывает голосовые заметки к связям и передаёт звук трансивера на ваш телефон («Удалённая станция»).</string>
                        <key>NSLocalNetworkUsageDescription</key>
                        <string>QSO-LOG обменивается журналом с вашими устройствами в домашней сети и подключается к трансиверу по сети.</string>
                        <key>LSAppNapIsDisabled</key>
                        <true/>
                    """.trimIndent()
                }
            }
            windows {
                // MSI/EXE want three numbers: "3.0" -> "3.0.0".
                packageVersion = (appVersion.split('.') + listOf("0", "0")).take(3).joinToString(".")
                iconFile.set(project.file("icons/icon.ico"))
                menuGroup = "QSO-LOG"
                shortcut = true
                menu = true
                upgradeUuid = "6f1d0a52-3c3e-4f7e-9a51-5b8c2f0e9a11"
            }
            linux {
                iconFile.set(project.file("icons/icon.png"))
                packageName = "qso-log"
                debMaintainer = "R3XED <13299424+vladkondratyev@users.noreply.github.com>"
                menuGroup = "HamRadio"
                appCategory = "hamradio"
                shortcut = true
            }
        }
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// README screenshots with made-up data: docs/screenshots/desktop-*.png
tasks.register<JavaExec>("screenshots") {
    dependsOn("testClasses")
    classpath = sourceSets["test"].runtimeClasspath
    // -PshotsMain=… -PshotsOut=…: another generator (checks during development) or another folder.
    mainClass.set(providers.gradleProperty("shotsMain").orElse("ru.r3xed.qsolog.ScreenshotsKt"))
    args(listOf(providers.gradleProperty("shotsOut").orElse(rootProject.file("docs/screenshots").absolutePath).get()) +
        providers.gradleProperty("shotsArgs").orElse("").get().split(' ').filter { it.isNotBlank() })
    jvmArgs("-Djava.awt.headless=true")
}

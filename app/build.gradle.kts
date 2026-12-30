import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":core"))
    implementation(project(":module-plan"))
    implementation(project(":module-announcements"))
    implementation(project(":module-statistics"))
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.json)
    implementation(libs.slf4j.nop)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.trinityutility.app.MainKt"

        nativeDistributions {
            // Moduły runtime potrzebne przez SQLite JDBC / PDFBox / OkHttp.
            modules("java.sql", "java.naming", "java.logging", "java.xml", "java.management", "jdk.unsupported")
            targetFormats(
                TargetFormat.Deb,
                TargetFormat.Rpm,
                TargetFormat.AppImage,
                TargetFormat.Dmg,
                TargetFormat.Exe,
                TargetFormat.Msi
            )
            packageName = "Trinity Utility"
            packageVersion = "1.0.0"
            description = "Trinity Utility – narzędzia parafialne (Plan miesiąca, Ogłoszenia, Statystyka)"
            vendor = "Parafia Świętej Trójcy w Warszawie"
            copyright = "© 2026 Trinity Utility. Licencja GPL-3.0."
            licenseFile.set(rootProject.file("LICENSE"))

            linux {
                packageName = "trinity-utility"
                // jpackage sam dokleja nazwę wydawcy w formacie „Wydawca <e-mail>”.
                debMaintainer = "kontakt@trojca.waw.pl"
                menuGroup = "Office"
                appCategory = "Office"
                iconFile.set(project.file("icons/trinity-utility.png"))
                // Tworzy wpis w menu aplikacji (.desktop) ze skrótem i ikoną.
                shortcut = true
            }

            windows {
                packageName = "Trinity Utility"
                menuGroup = "Trinity Utility"
                shortcut = true
                iconFile.set(project.file("icons/trinity-utility.ico"))
                upgradeUuid = "3f0e8f1a-6b1f-4d2e-9a5c-7b6c1d8e9f01"
            }

            macOS {
                packageName = "Trinity Utility"
                bundleID = "com.trinityutility.app"
                dockName = "Trinity Utility"
                iconFile.set(project.file("icons/trinity-utility.icns"))
            }
        }
    }
}

// jpackage z JDK 25 przy pakowaniu .deb z gotowego app-image gubi ikonę --icon
// i wpisuje do .desktop domyślną ikonę Java. Po zbudowaniu pakietu podmieniamy
// plik ikony wskazywany przez wpis .desktop na właściwą ikonę aplikacji.
val fixDebIcon = tasks.register<Exec>("fixDebIcon") {
    group = "compose desktop"
    description = "Podmienia domyślną ikonę jpackage w pakiecie .deb na ikonę Trinity Utility."
    onlyIf { System.getProperty("os.name").lowercase().contains("linux") }
    val debFile = layout.buildDirectory.file("compose/binaries/main/deb/trinity-utility_1.0.0_amd64.deb")
    val icon = project.file("icons/trinity-utility-256.png")
    doFirst {
        val deb = debFile.get().asFile
        if (!deb.isFile) {
            throw GradleException("Nie znaleziono pakietu .deb do naprawy ikony: ${deb.absolutePath}")
        }
    }
    commandLine(
        "bash",
        rootProject.file("scripts/fix-deb-icon.sh").absolutePath,
        debFile.get().asFile.absolutePath,
        icon.absolutePath
    )
}

tasks.matching { it.name == "packageDeb" }.configureEach {
    finalizedBy(fixDebIcon)
}

// Wtyczka Compose Desktop 1.13 dla formatu AppImage tworzy tylko katalog app-image
// (jpackage nie obsługuje natywnie AppImage). Ten task składa z niego właściwy plik .AppImage.
tasks.register<Exec>("packageAppImageFile") {
    group = "compose desktop"
    description = "Buduje przenośny plik .AppImage (Linux x86_64) z dystrybucji app-image."
    dependsOn("createDistributable")
    onlyIf { System.getProperty("os.name").lowercase().contains("linux") }

    val script = rootProject.file("scripts/build-appimage.sh")
    val outputDir = layout.buildDirectory.dir("compose/binaries/main/appimage")
    val outputFile = outputDir.map { it.file("TrinityUtility-1.0.0-x86_64.AppImage") }

    doFirst { outputDir.get().asFile.mkdirs() }
    commandLine("bash", script.absolutePath, outputFile.get().asFile.absolutePath)
}

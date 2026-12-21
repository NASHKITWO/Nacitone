import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(21)
    sourceSets.main {
        // Pakai ulang lapisan data YouTube Music apa adanya dari modul Android (hampir murni Kotlin).
        kotlin.srcDir("../innertube/src/main/kotlin")
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.innertubex)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.client.encoding)
    // Pemutar audio: memakai VLC yang terpasang di komputer.
    implementation("uk.co.caprica:vlcj:4.8.3")

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.nacitone.desktop.MainKt"
        // Heap dibatasi dan GC G1 dengan jeda pendek agar animasi dan pemutaran tidak tersendat.
        jvmArgs += listOf("-Xms96m", "-Xmx768m", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=40")
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "Nacitone"
            // jlink minimal runtime omits java.net.http (HttpClient) and TLS providers; ship every JDK module.
            includeAllModules = true
            packageVersion = "1.4.21"
            description = "Klien YouTube Music"
            vendor = "Nacitone"
            windows {
                iconFile.set(project.file("icons/nacitone.ico"))
                menu = true
                shortcut = true
                dirChooser = false
                perUserInstall = true
                menuGroup = "Nacitone"
                upgradeUuid = "6f1c3a52-8d47-4b9e-a3c1-2e5b7d90f4a8"
            }
        }
    }
}

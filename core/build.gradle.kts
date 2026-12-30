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
    api(compose.desktop.currentOs)
    api(compose.material3)
    api(libs.compose.icons.extended)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.coroutines.swing)
    testImplementation(libs.junit)
}

// Root build file for Trinity Utility.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose) apply false
}

allprojects {
    group = "com.trinityutility"
    version = "1.0.0"
}

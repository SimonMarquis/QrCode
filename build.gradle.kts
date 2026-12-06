plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // AGP 9.x ships a built-in Kotlin Gradle plugin (2.2.10); declaring the compose compiler plugin
    // (kotlin 2.4.21) here upgrades it on the buildscript classpath so compiler and plugin versions match.
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.ksp) apply false
    alias(libs.plugins.google.hilt) apply false
    alias(libs.plugins.google.playServices) apply false
}

plugins {
    id("com.android.application") version "9.4.0" apply false
    // AGP 9 has built-in Kotlin: the org.jetbrains.kotlin.android plugin is no longer applied.
    // Only the Compose compiler plugin is needed (2.2.10 = the Kotlin version AGP 9.4 builds with).
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}

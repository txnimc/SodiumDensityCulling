pluginManagement {
    repositories {
        // RetroFuturaGradle
        maven("https://nexus.gtnewhorizons.com/repository/public/") {
            mavenContent {
                includeGroup("com.gtnewhorizons")
                includeGroupByRegex("com\\.gtnewhorizons\\..+")
            }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    // downloads the Java 8 the old versions need
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = providers.gradleProperty("mod.id").get()

// one project per Minecraft version, each with its own source
listOf("1.12.2", "1.7.10").filter { file("$it/src").isDirectory }.forEach { include(it) }

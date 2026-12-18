pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
}

stonecutter {
    // Alle Zielversionen. Neue Version = hier eintragen + versions/<ver>/gradle.properties anlegen.
    create(rootProject) {
        versions("26.2", "26.3", "26.4", "26.4.1")
        vcsVersion = "26.2"
    }
}

rootProject.name = "TradeRecycler"

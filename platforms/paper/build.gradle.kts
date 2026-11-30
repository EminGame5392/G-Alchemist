// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

// Плагин G-Alchemist для Paper/Purpur 1.16.5 поверх G-Core legacy.
plugins {
    id("gmc.java8-library-conventions")
}

dependencyLocking {
    ignoredDependencies.add("com.destroystokyo.paper:paper-api")
}

tasks.named<ProcessResources>("processResources") {
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

dependencies {
    implementation(project(":api"))
    implementation(project(":common"))
    // G-Core не встраивается: на сервере его классы даёт плагин G-Core (depend).
    compileOnly(libs.g.core.api)
    testImplementation(libs.g.core.api)
    compileOnly(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
    testImplementation(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
}

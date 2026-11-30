// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

// Плагин только для тестового стенда Purpur 1.16.5: экономика Vault в памяти с режимами сбоя,
// журнал событий G-Alchemist и сверка VanillaPotionTable с сервером. Не публикуется и не входит
// в дистрибутив. Проверяется журналом стенда, поэтому порог покрытия к нему не применяется.
plugins {
    id("gmc.java8-library-conventions")
}

dependencyLocking {
    ignoredDependencies.add("com.destroystokyo.paper:paper-api")
}

dependencies {
    // Классы G-Alchemist на стенде даёт сам плагин G-Alchemist (depend).
    compileOnly(project(":api"))
    compileOnly(project(":common"))
    compileOnly(project(":platforms:paper"))
    compileOnly(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
    // На стенде классы Vault даёт плагин Vault 1.7.3 (аудит 2026-11-07).
    compileOnly(libs.vault.api) {
        isTransitive = false
    }
}

tasks.named<ProcessResources>("processResources") {
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.named<Jar>("jar") {
    archiveBaseName = "G-AlchemistTestEconomy"
}

tasks.named("jacocoTestCoverageVerification") {
    enabled = false
}

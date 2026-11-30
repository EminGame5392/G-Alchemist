// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

// Публичный Java 8 API G-Alchemist: Bukkit-события смешивания (решение Р15).
plugins {
    id("gmc.java8-library-conventions")
}

// Уникальный snapshot paper-api закреплён каталогом и SHA-256, как в G-Core.
dependencyLocking {
    ignoredDependencies.add("com.destroystokyo.paper:paper-api")
}

dependencies {
    compileOnly(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
    testImplementation(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
}

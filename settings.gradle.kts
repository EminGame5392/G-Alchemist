// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

import org.gradle.api.initialization.resolve.RepositoriesMode

pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        // Только Paper API 1.16.5 и его parent POM.
        exclusiveContent {
            forRepository {
                maven("https://repo.papermc.io/repository/maven-public/") {
                    name = "papermc"
                }
            }
            filter {
                includeModule("com.destroystokyo.paper", "paper-api")
                includeModule("com.destroystokyo.paper", "paper-parent")
            }
        }
        // Только VaultAPI: JitPack собирает его из тега GitHub (аудит 2026-11-07).
        exclusiveContent {
            forRepository {
                maven("https://jitpack.io") {
                    name = "jitpack"
                }
            }
            filter {
                includeModule("com.github.MilkBowl", "VaultAPI")
            }
        }
    }
}

// G-Core API ещё не опубликован: подставляется проектом соседнего репозитория ядра.
includeBuild("../G-Core")

rootProject.name = "g-alchemist"

include(
    "api",
    "common",
    "platforms:paper",
    "integrations:vault",
    "distributions:legacy",
    "integration-tests:test-economy",
)

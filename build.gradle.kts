// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.wrapper.Wrapper
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService

plugins {
    base
}

group = providers.gradleProperty("gmcGroup").get()
version = providers.gradleProperty("gmcVersion").get()

allprojects {
    group = rootProject.group
    version = rootProject.version

    dependencyLocking {
        lockAllConfigurations()
    }
}

tasks.named<Wrapper>("wrapper") {
    gradleVersion = "9.8.2"
    distributionType = Wrapper.DistributionType.BIN
    distributionSha256Sum = "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607"
}

val verifySourceHeaders = tasks.register<Exec>("verifySourceHeaders") {
    group = "verification"
    description = "Verifies mandatory author and license headers in source files."
    workingDir = rootDir
    commandLine("sh", layout.projectDirectory.file("scripts/verify-source-headers.sh"))
}

val verifyApiSurface = tasks.register<Exec>("verifyApiSurface") {
    group = "verification"
    description = "Compares the Java 8 public API of :api against the MVP baseline."
    dependsOn(":api:classes")
    workingDir = rootDir
    doFirst {
        val toolchains = project(":api").extensions.getByType<JavaToolchainService>()
        val java8 = toolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(8)
        }.get()
        commandLine(
            "sh",
            layout.projectDirectory.file("scripts/verify-api-surface.sh"),
            project(":api").layout.buildDirectory.dir("classes/java/main").get().asFile,
            layout.projectDirectory.file("config/api/g-alchemist-api-1.0.0-mvp.txt"),
            java8.metadata.installationPath.file("bin/javap"),
        )
    }
}

tasks.register("apiCompatibilityCheck") {
    group = "verification"
    description = "Verifies the stable G-Alchemist API surface."
    dependsOn(verifyApiSurface)
}

subprojects {
    pluginManager.withPlugin("base") {
        val subprojectCheck = tasks.named("check")
        rootProject.tasks.named("check") {
            dependsOn(subprojectCheck)
        }
    }
}

tasks.named("check") {
    dependsOn(verifySourceHeaders)
    dependsOn(verifyApiSurface)
}

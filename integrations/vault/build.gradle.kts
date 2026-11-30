// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

// Необязательная интеграция с Vault Economy. Классы Vault есть только при компиляции:
// тесты и runtime их из JitPack-JAR не загружают (аудит 2026-11-07).
plugins {
    id("gmc.java8-library-conventions")
}

// VaultEconomyBridge — единственный класс с типами Vault. Без классов Vault на classpath тестов
// он не исполняется (аудит запрещает выполнять JitPack-JAR), поэтому исключён из подсчёта
// покрытия только здесь; порог 80% не меняется. Проверяется на стенде (этап 7).
val vaultBridgeExcluded = "**/VaultEconomyBridge*.class"
listOf("jacocoTestReport", "jacocoTestCoverageVerification").forEach { name ->
    tasks.named(name) {
        val task = this as JacocoReportBase
        task.classDirectories.setFrom(
            files(sourceSets.main.get().output.classesDirs).asFileTree.matching {
                exclude(vaultBridgeExcluded)
            },
        )
    }
}

dependencyLocking {
    ignoredDependencies.add("com.destroystokyo.paper:paper-api")
}

dependencies {
    implementation(project(":platforms:paper"))
    compileOnly(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
    compileOnly(libs.vault.api) {
        isTransitive = false
    }
    testImplementation(libs.paper.api) {
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
}

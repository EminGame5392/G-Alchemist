// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.zip.ZipFile

// Серверный JAR линии legacy (Paper/Purpur 1.16.5). Собирает только собственные модули:
// G-Core, Paper и Vault на сервере дают их плагины, сторонние библиотеки не встраиваются.
plugins {
    id("gmc.java8-library-conventions")
    alias(libs.plugins.shadow)
}

base {
    archivesName = "G-Alchemist"
}

dependencies {
    implementation(project(":integrations:vault"))
}

tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier = "legacy"
    from(rootProject.file("LICENSE")) {
        into("META-INF")
        rename { "LICENSE-G-Alchemist.txt" }
    }
    mergeServiceFiles()
    exclude("META-INF/maven/**")
    exclude("module-info.class")
}

tasks.named("assemble") {
    dependsOn(tasks.named("shadowJar"))
}

// Проверка готового JAR: только собственные классы Java 8, обязательные ресурсы, версия
// в plugin.yml и зависимости плагина.
val verifyLegacyJar = tasks.register("verifyLegacyJar") {
    group = "verification"
    description = "Checks the legacy plugin JAR layout."
    val jar = tasks.named<ShadowJar>("shadowJar").flatMap { it.archiveFile }
    inputs.file(jar)
    val expectedVersion = project.version.toString()
    doLast {
        val allowed = listOf(
            "xyz/gortex/gmcplugins/alchemist/", "META-INF/", "galchemist/", "plugin.yml",
        )
        val problems = mutableListOf<String>()
        ZipFile(jar.get().asFile).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            for (name in names) {
                if (name.endsWith("/")) continue
                if (allowed.none { name.startsWith(it) }) problems += "unexpected entry $name"
                if (name.startsWith("META-INF/versions/")) problems += "unexpected entry $name"
                if (name.endsWith(".class")) {
                    zip.getInputStream(zip.getEntry(name)).use { input ->
                        val header = ByteArray(8)
                        if (input.read(header) == 8) {
                            val major = ((header[6].toInt() and 0xff) shl 8) or (header[7].toInt() and 0xff)
                            if (major > 52) problems += "$name has class file version $major"
                        }
                    }
                }
            }
            val required = listOf(
                "plugin.yml",
                "META-INF/LICENSE-G-Alchemist.txt",
                "galchemist/settings.yml",
                "galchemist/menu.yml",
                "galchemist/ru_RU.yml",
                "META-INF/services/xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProviderFactory",
                "xyz/gortex/gmcplugins/alchemist/paper/GAlchemistPlugin.class",
                "xyz/gortex/gmcplugins/alchemist/api/event/AlchemistMixSuccessEvent.class",
                "xyz/gortex/gmcplugins/alchemist/common/MixRules.class",
                "xyz/gortex/gmcplugins/alchemist/vault/VaultMoneyFactory.class",
            )
            required.filterNot { it in names }.forEach { problems += "missing entry $it" }
            zip.getEntry("plugin.yml")?.let { entry ->
                val yaml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).readText()
                if (!yaml.contains("version: '$expectedVersion'")) problems += "plugin.yml version is not $expectedVersion"
                if (!yaml.contains("depend: [G-Core]")) problems += "plugin.yml does not depend on G-Core"
                if (!yaml.contains("softdepend: [Vault, DeluxeMenus]")) {
                    problems += "plugin.yml does not declare Vault and DeluxeMenus as optional integrations"
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException("Legacy JAR check failed:\n" + problems.joinToString("\n"))
        }
    }
}

tasks.named("check") {
    dependsOn(verifyLegacyJar)
}

// В модуле нет собственного кода: покрытие проверяется в модулях-источниках.
tasks.named("jacocoTestCoverageVerification") {
    enabled = false
}

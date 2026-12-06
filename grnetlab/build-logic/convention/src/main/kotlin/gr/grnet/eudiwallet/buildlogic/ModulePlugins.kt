/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package gr.grnet.eudiwallet.buildlogic

import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.FileCollectionDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * The plugins our modules apply right after upstream's recipe (grnetlab/docs/adr/0004-*):
 *
 * ```
 * plugins {
 *     id("project.jvm.library")
 *     id("grnetlab.core")
 * }
 * ```
 *
 * Each one checks that the module is one of ours of its kind with upstream's recipe already
 * applied, makes compiler warnings errors in this module only (S1), checks its dependencies
 * (A1, A3) and registers its task grnetlabCheck. A core module also gets a Kover minimum.
 */
abstract class ModulePlugin(private val kind: ModuleKind) : Plugin<Project> {
    override fun apply(target: Project) {
        val module = moduleOf(target, target.path)
        if (module !is Module.Ours || module.kind != kind) {
            throw GradleException(
                "grnetlab: ${kind.pluginId} is for modules found by grnetlab/gradle/settings.gradle.kts " +
                    "whose name ends in ${kind.suffix}, not ${target.path} in ${target.projectDir}"
            )
        }
        if (!target.pluginManager.hasPlugin(kind.upstreamRecipe)) {
            throw GradleException(
                """grnetlab: in ${target.path}, id("${kind.upstreamRecipe}") comes before """ +
                    """id("${kind.pluginId}") in plugins { }"""
            )
        }
        // Registered after the recipe's own action, which sets the flag from a project property.
        target.tasks.withType<KotlinCompilationTask<*>>().configureEach {
            compilerOptions.allWarningsAsErrors.set(true)
        }
        checkDependencies(target, module)
        val checks = configure(target)
        target.tasks.register(CHECK_TASK) {
            group = "verification"
            description = "The fork's checks of this module: ${checks.joinToString()}."
            dependsOn(checks)
        }
    }

    /** What the kind adds; returns the tasks grnetlabCheck runs. */
    protected abstract fun configure(project: Project): List<String>

    companion object {
        const val CHECK_TASK = "grnetlabCheck"
    }
}

/** Plain Kotlin rules and models; tests and a coverage minimum. */
class CoreModulePlugin : ModulePlugin(ModuleKind.CORE) {
    override fun configure(project: Project): List<String> {
        project.tasks.withType<KotlinCompilationTask<*>>().configureEach {
            compilerOptions.freeCompilerArgs.set(coreCompilerArgs(compilerOptions.freeCompilerArgs.get()))
        }
        project.pluginManager.apply("org.jetbrains.kotlinx.kover")
        project.extensions.configure<KoverProjectExtension> {
            reports {
                verify {
                    rule {
                        minBound(CORE_MIN_LINE_COVERAGE)
                    }
                }
            }
        }
        return listOf("test", "koverVerify")
    }

    companion object {
        /** Percent of lines the unit tests cover in each core module. */
        const val CORE_MIN_LINE_COVERAGE = 80
    }
}

/** Translation to upstream and wallet-core; Koin wiring. */
class AdapterModulePlugin : ModulePlugin(ModuleKind.ADAPTER) {
    override fun configure(project: Project): List<String> = listOf(ANDROID_UNIT_TESTS)
}

/** Our screens. */
class FeatureModulePlugin : ModulePlugin(ModuleKind.FEATURE) {
    override fun configure(project: Project): List<String> = listOf(ANDROID_UNIT_TESTS)
}

/** Our Android modules build only upstream's flavours, and the app uses their demo variant. */
private const val ANDROID_UNIT_TESTS = "testDemoDebugUnitTest"

/** Configurations of a module's main code that name libraries. */
private val MAIN_CONFIGURATIONS = setOf("api", "implementation", "compileOnly", "compileOnlyApi", "runtimeOnly")

private fun moduleOf(project: Project, path: String): Module? {
    val target = project.rootProject.findProject(path) ?: return Module.Other(path)
    return Module.of(path, target.projectDir.relativeTo(project.rootDir).invariantSeparatorsPath)
}

/** Fails the build at the first dependency the rules forbid, whenever it is declared. */
private fun checkDependencies(project: Project, module: Module.Ours) {
    project.configurations.configureEach {
        val configuration = name
        dependencies.configureEach {
            val problem = when (val dependency = this) {
                is ProjectDependency -> {
                    val target = moduleOf(project, dependency.path)
                        ?: Module.Other(dependency.path)
                    dependencyViolation(module, target)
                }
                is ExternalModuleDependency ->
                    if (configuration in MAIN_CONFIGURATIONS) libraryViolation(module, dependency.group) else null
                // A jar named by path has no group: a core module may not use one (A1).
                is FileCollectionDependency ->
                    if (configuration in MAIN_CONFIGURATIONS) libraryViolation(module, null) else null
                else -> null
            }
            if (problem != null) {
                throw GradleException(
                    "grnetlab: ${project.path} $configuration(${describe(this)}): $problem. " +
                        "Rules: grnetlab/docs/ARCHITECTURE.md, \"Dependency directions\""
                )
            }
        }
    }
}

private fun describe(dependency: org.gradle.api.artifacts.Dependency): String = when (dependency) {
    is ProjectDependency -> "project(\"${dependency.path}\")"
    else -> listOfNotNull(dependency.group, dependency.name, dependency.version).joinToString(":")
}

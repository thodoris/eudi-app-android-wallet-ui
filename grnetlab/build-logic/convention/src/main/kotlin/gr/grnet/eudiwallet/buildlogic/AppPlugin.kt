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

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * The app's flavour grnetlab, named by hook H2 in app/build.gradle.kts right after upstream's
 * recipe (grnetlab/docs/adr/0004-*). It sits beside upstream's demo and dev, which stay
 * upstream's, and falls back to demo in every library module, so upstream's code and demo
 * configuration compile unchanged. The app's name comes from app/src/grnetlab/AndroidManifest.xml.
 * Every adapter and screen module of ours joins the flavour (grnetlabImplementation), so a new
 * module needs no line here. The flavour's Kotlin, ours only, compiles with warnings as errors (S1).
 * The flavour's unit tests get upstream's test helpers.
 */
class AppPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        if (!target.pluginManager.hasPlugin(APP_RECIPE)) {
            throw GradleException(
                """grnetlab: in ${target.path}, id("$APP_RECIPE") comes before id("grnetlab.app") in plugins { }"""
            )
        }
        val version = upstreamVersion(target.rootDir.resolve(BASE_FILE).readText())
        target.extensions.configure<ApplicationExtension> {
            productFlavors {
                create(FLAVOR) {
                    dimension = FLAVOR_DIMENSION
                    matchingFallbacks += UPSTREAM_FLAVOR
                    applicationId = APP_ID
                    versionName = versionName(version)
                    // As upstream's flavours set it; our manifest replaces the whole label.
                    manifestPlaceholders["appNameSuffix"] = ""
                }
            }
        }
        // Registered after the recipe's own action, which sets the flag from a project property.
        target.tasks.withType<KotlinCompilationTask<*>>().configureEach {
            if (compilesOnlyOurAppCode(name)) compilerOptions.allWarningsAsErrors.set(true)
        }
        target.rootProject.subprojects.map { it.path }.filter(::joinsApp).sorted().forEach { path ->
            target.dependencies.add("${FLAVOR}Implementation", target.dependencies.project(mapOf("path" to path)))
        }
        target.dependencies.add(
            FLAVOR_TEST_IMPLEMENTATION,
            target.dependencies.project(mapOf("path" to UPSTREAM_TEST_HELPERS)),
        )
    }
}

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

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// grnetlab: the plugins the app and our modules apply after upstream's recipe
// (grnetlab/docs/adr/0004-*).
// Android, Kotlin and Kover come from the app build's root classpath at run time, as in
// upstream's build-logic, so they are compileOnly here.

plugins {
    `kotlin-dsl`
}

group = "gr.grnet.eudiwallet.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.kotlinx.kover.gradlePlugin)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnit()
}

gradlePlugin {
    plugins {
        register("grnetlabApp") {
            id = "grnetlab.app"
            implementationClass = "gr.grnet.eudiwallet.buildlogic.AppPlugin"
        }
        register("grnetlabCore") {
            id = "grnetlab.core"
            implementationClass = "gr.grnet.eudiwallet.buildlogic.CoreModulePlugin"
        }
        register("grnetlabAdapter") {
            id = "grnetlab.adapter"
            implementationClass = "gr.grnet.eudiwallet.buildlogic.AdapterModulePlugin"
        }
        register("grnetlabFeature") {
            id = "grnetlab.feature"
            implementationClass = "gr.grnet.eudiwallet.buildlogic.FeatureModulePlugin"
        }
    }
}

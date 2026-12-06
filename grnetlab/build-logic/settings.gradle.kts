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

// grnetlab: our build logic (grnetlab/docs/adr/0004-*), included by hook H1 in the root
// settings.gradle.kts, inside pluginManagement { }. Like upstream's build-logic it reads
// upstream's version catalog, so it compiles against the plugin versions the app builds with.
// Its tests run as a build of their own: ./gradlew -p grnetlab/build-logic check
// Changing this build is a change to the checks: only the maintainer merges the pull request.

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "grnetlab-build-logic"
include(":convention")

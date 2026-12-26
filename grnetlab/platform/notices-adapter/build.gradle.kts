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

// grnetlab: tells the user with a notification when upstream's check records that an issuer revoked,
// suspended or restored a document, and whether this phone shows such notifications
// (grnetlab/docs/adr/0019-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.notices.adapter"
}

dependencies {
    implementation(project(":grnetlab-notices-core"))
    implementation(project(":grnetlab-profile-core"))
    // The documents, and whether "Reset wallet" is running.
    implementation(project(":core-logic"))
    // Upstream's records of blocked documents; core-logic does not pass them on.
    implementation(project(":storage-logic"))
    implementation(project(":business-logic"))
    implementation(project(":resources-logic"))
    // The supertype of upstream's DatabaseService.
    implementation(libs.androidx.room)
    testImplementation(project(":test-logic"))
}

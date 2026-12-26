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

// grnetlab: the files of each profile's wallet (documents, issuance records, the app's database),
// upstream's database opened from them, and "Reset wallet" for every profile
// (grnetlab/docs/adr/0012-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.profile.wallet"
}

dependencies {
    implementation(project(":grnetlab-profile-core"))
    // "Reset wallet" removes the notices about its documents.
    implementation(project(":grnetlab-notices-adapter"))
    // wallet-core, which passes multipaz on, and upstream's reset.
    implementation(project(":core-logic"))
    // Upstream's database and what its reset is made from; core-logic does not pass them on.
    implementation(project(":storage-logic"))
    implementation(project(":business-logic"))
    implementation(project(":authentication-logic"))
    implementation(project(":resources-logic"))
    // The supertype of upstream's DatabaseService.
    implementation(libs.androidx.room)
    testImplementation(project(":test-logic"))
}

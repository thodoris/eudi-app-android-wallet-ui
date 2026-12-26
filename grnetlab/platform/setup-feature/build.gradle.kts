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

// grnetlab: our platform screens (package gr.grnet.eudiwallet.setup): the start gate, which
// wraps upstream's SplashInteractor for key protection's first-start wait
// (grnetlab/docs/adr/0006-*); what the side menu and Settings list, around upstream's
// DashboardInteractor and SettingsInteractor (hooks H6 and H5, grnetlab/docs/adr/0017-*), and the
// screens they lead to; and the blocking screen.
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.feature")
    id("grnetlab.feature")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.setup"
}

dependencies {
    implementation(project(":grnetlab-profile-core"))
    implementation(project(":grnetlab-key-protection-core"))
    implementation(project(":grnetlab-key-protection-adapter"))
    // Whether this phone shows the notices about documents.
    implementation(project(":grnetlab-notices-adapter"))
    // The check of the open profile's servers.
    implementation(project(":grnetlab-server-check-adapter"))
    // The profile switch and the app's language.
    implementation(project(":grnetlab-upstream-adapter"))
    // The start gate wraps upstream's SplashInteractor, the menus its DashboardInteractor and
    // SettingsInteractor (ADR-0002, update 2026-12-08).
    implementation(project(":startup-feature"))
    implementation(project(":dashboard-feature"))
}

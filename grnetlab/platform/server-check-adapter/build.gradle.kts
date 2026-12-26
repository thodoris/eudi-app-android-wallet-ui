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

// grnetlab: whether the servers of the open profile answer and fit its settings, asked as a scanned
// QR code asks them, without a key, a document or a request to sign in (grnetlab/docs/adr/0018-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.servercheck"
}

dependencies {
    implementation(project(":grnetlab-profile-core"))
    // The configuration the wallet runs with, and wallet-core, which it passes on.
    implementation(project(":core-logic"))
    // The present session, in whose scope upstream keeps the wallet.
    implementation(project(":business-logic"))
    // The tests' wallet trusts a CA of their own, the way a profile states its trust.
    testImplementation(project(":grnetlab-trust-adapter"))
    testImplementation(project(":test-logic"))
    testImplementation(libs.ktor.client.mock)
}

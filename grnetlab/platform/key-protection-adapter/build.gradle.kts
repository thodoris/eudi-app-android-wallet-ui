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

// grnetlab: key protection on the phone: the StrongBox check with its TEE control (multipaz, as
// wallet-core makes its keys), its stored record, and wallet-core's key settings under the
// rule of :grnetlab-key-protection-core (grnetlab/docs/adr/0006-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.keyprotection.adapter"
}

dependencies {
    // api: the check's public state is core's KeyProtectionState.
    api(project(":grnetlab-key-protection-core"))
    // wallet-core, which passes multipaz on; core-logic passes wallet-core on.
    implementation(project(":core-logic"))
    // The check's log line goes to upstream's LogController; core-logic does not pass it on.
    implementation(project(":business-logic"))
    testImplementation(project(":test-logic"))
}

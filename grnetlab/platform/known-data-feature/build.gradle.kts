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

// grnetlab: two sets of screens on the history of the wallet's requests for data (package
// gr.grnet.eudiwallet.knowndata): "What they know about me", which data each organisation received
// (grnetlab/docs/adr/0013-*), and "Explain what just happened", one request in plain words
// (grnetlab/docs/adr/0015-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.feature")
    id("grnetlab.feature")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.knowndata"
}

dependencies {
    implementation(project(":grnetlab-known-data-core"))
    implementation(project(":grnetlab-known-data-adapter"))
}

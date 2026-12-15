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

// grnetlab: the trust settings of :grnetlab-trust-core as wallet-core's: one function that replaces
// every trust source of upstream's configuration (grnetlab/docs/adr/0010-*).
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    // Upstream's recipe for wallet-core and the library of the EU's trusted lists, whose types
    // wallet-core's trust settings take; core-logic passes only the first on.
    id("project.wallet.core")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.trust.adapter"
}

dependencies {
    // api: trustOnly takes core's TrustSettings.
    api(project(":grnetlab-trust-core"))
    // WalletCoreConfig, for what stays upstream's: the reader rule and the registration check.
    implementation(project(":core-logic"))
    testImplementation(project(":test-logic"))
}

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

// grnetlab: the demos of the menu "Wallet setup" as data (package gr.grnet.eudiwallet.demos): the
// steps a presenter follows and what the audience should notice, in our two languages, and what the
// wallet must have first (grnetlab/docs/adr/0016-*). :grnetlab-demos-adapter reads the wallet.
plugins {
    id("project.jvm.library")
    id("grnetlab.core")
}

dependencies {
    // api: a demo names its profile.
    api(project(":grnetlab-profile-core"))
    testImplementation(kotlin("test"))
}

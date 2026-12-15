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

// grnetlab: what a wallet trusts, as our own types: the CAs per kind of certificate and the rules
// for attestations (grnetlab/docs/adr/0010-*). It knows nothing about profiles, upstream or
// wallet-core; :grnetlab-trust-adapter translates it for wallet-core.
plugins {
    id("project.jvm.library")
    id("grnetlab.core")
}

dependencies {
    testImplementation(kotlin("test"))
}

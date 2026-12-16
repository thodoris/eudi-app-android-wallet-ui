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

// grnetlab: the profiles for the Large Scale Pilot WE BUILD, as data only: its servers, the CAs on
// its lists and the rules for its attestations (grnetlab/pilots/webuild/README.md). The app's
// BuildProfiles.kt puts them in the build.
plugins {
    id("project.jvm.library")
    id("grnetlab.core")
}

dependencies {
    // api: the profiles are Profile objects. It brings :grnetlab-trust-core, whose types they hold.
    api(project(":grnetlab-profile-core"))
    testImplementation(kotlin("test"))
}

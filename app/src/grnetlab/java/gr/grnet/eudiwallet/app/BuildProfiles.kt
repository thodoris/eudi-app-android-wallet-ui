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

package gr.grnet.eudiwallet.app

import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.webuild.WeBuildProfiles
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * The profiles of this build, in the order the screens show them: the platform's, then the pilots'.
 * A pilot's profile joins here, with one line, because platform code may not name pilots
 * (grnetlab/docs/adr/0008-*). A first start takes Upstream demo, which changes nothing.
 */
internal val buildProfiles = ProfileCatalog(
    profiles = BuiltInProfiles.ALL + WeBuildProfiles.ALL,
    default = BuiltInProfiles.UPSTREAM_DEMO,
)

/** Binds [buildProfiles], which the profile store, the switch rules and the screens read. */
internal val buildProfilesModule: Module = module { single { buildProfiles } }

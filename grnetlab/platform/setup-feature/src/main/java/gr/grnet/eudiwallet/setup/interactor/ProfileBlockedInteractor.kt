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

package gr.grnet.eudiwallet.setup.interactor

import gr.grnet.eudiwallet.profile.ActiveProfile

/** What the blocking screen shows. */
interface ProfileBlockedInteractor {
    /** The id of the stored profile, which this build does not have. */
    fun getStoredProfileId(): String
}

/** [active]: the profile this process runs with; the start gate leads here only when it is unknown. */
class ProfileBlockedInteractorImpl(
    private val active: ActiveProfile,
) : ProfileBlockedInteractor {
    override fun getStoredProfileId(): String = active.id.value
}

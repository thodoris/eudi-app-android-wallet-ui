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

import eu.europa.ec.businesslogic.config.AppFlavor
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.di.provideWalletCoreConfig
import eu.europa.ec.corelogic.provider.RegistrationCheckProvider
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RuntimeEnvironment

/**
 * Upstream's configuration of this build (its demo flavour), made as upstream's module makes it, with
 * the user's check of registration certificates off, as it starts. A new one at each call: a profile
 * may change the one instance that upstream's configuration holds. Needs Robolectric.
 *
 * Upstream picks its servers by the flavour that ConfigLogic names. The real one needs the signing library,
 * which is not on this module's compile classpath; that it names demo in this build is checked by
 * BuiltInProfilesConfigTest, which reads demo's addresses through it.
 */
internal fun upstreamConfiguration(): WalletCoreConfig = provideWalletCoreConfig(
    configLogic = mock<ConfigLogic> { on { appFlavor } doReturn AppFlavor.DEMO },
    registrationCheckProvider = RegistrationCheckOff(),
    resourceProvider = ResourceProviderImpl(RuntimeEnvironment.getApplication()),
)

/** Upstream's configuration reads this while it builds: a suspend call, which a plain mock answers with null. */
private class RegistrationCheckOff : RegistrationCheckProvider {
    override suspend fun isEnabled(): Boolean = false

    override suspend fun setEnabled(enabled: Boolean) = Unit
}

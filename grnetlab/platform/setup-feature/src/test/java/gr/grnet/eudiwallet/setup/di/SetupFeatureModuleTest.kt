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

package gr.grnet.eudiwallet.setup.di

import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.businesslogic.controller.storage.PrefKeys
import eu.europa.ec.commonfeature.interactor.QuickPinInteractor
import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.startupfeature.di.featureStartupModule
import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashInteractorImpl
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.setup.interactor.StartGateSplashInteractor
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.mock

class SetupFeatureModuleTest {
    @Test
    fun `loaded after upstream's module, the start gate wraps upstream's splash interactor`() {
        val koin = koinApplication {
            modules(
                module {
                    factory<QuickPinInteractor> { mock() }
                    factory<UiSerializer> { mock() }
                    factory<ResourceProvider> { mock() }
                    factory<WalletCoreDocumentsController> { mock() }
                    factory<ConfigLogic> { mock() }
                    factory<PrefKeys> { mock() }
                    single<StrongBoxCheck> { mock() }
                },
                featureStartupModule,
                setupFeatureModule,
            )
        }.koin

        val interactor = koin.get<SplashInteractor>()

        assertTrue(interactor is StartGateSplashInteractor)
        assertTrue((interactor as StartGateSplashInteractor).inner is SplashInteractorImpl)
    }
}

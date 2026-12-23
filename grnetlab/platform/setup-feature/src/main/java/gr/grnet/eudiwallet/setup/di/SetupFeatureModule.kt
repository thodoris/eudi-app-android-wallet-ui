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

import eu.europa.ec.dashboardfeature.di.provideSettingsInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.startupfeature.di.provideSplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.uilogic.config.ConfigUILogic
import eu.europa.ec.uilogic.di.provideConfigUILogic
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.setup.config.VariantConfigUILogic
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.interactor.SetupInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.StartGateSplashInteractor
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutes
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutesImpl
import gr.grnet.eudiwallet.setup.interactor.VariantSettingsInteractor
import gr.grnet.eudiwallet.setup.ui.blocked.ProfileBlockedViewModel
import gr.grnet.eudiwallet.setup.ui.profileswitch.ProfileSwitchViewModel
import gr.grnet.eudiwallet.setup.ui.setup.SetupViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Our platform screens' bindings. Loaded after upstream's modules (hook H3), so the start gate,
 * our Settings entry and our UI configuration replace upstream's SplashInteractor,
 * SettingsInteractor and ConfigUILogic bindings (the composition test lists them); each wraps
 * upstream's own, made as upstream's module makes it. The active profile and the profile switch
 * come from upstreamAdapterModule.
 */
val setupFeatureModule = module {
    factory<SplashInteractor> {
        StartGateSplashInteractor(
            inner = provideSplashInteractor(get(), get(), get(), get(), get(), get()),
            check = get(),
            active = get(),
            switcher = get(),
        )
    }
    single<ConfigUILogic> { VariantConfigUILogic(base = provideConfigUILogic()) }
    factory<SetupInteractor> {
        SetupInteractorImpl(
            active = get(),
            profiles = get<ProfileCatalog>().profiles,
            walletCoreConfig = get(),
            strongBoxCheck = get(),
            resourceProvider = get(),
            logController = get(),
            switchRoutes = get(),
        )
    }
    factory<SettingsInteractor> {
        VariantSettingsInteractor(
            base = provideSettingsInteractor(get(), get(), get(), get(), get(), get(), get()),
            resourceProvider = get(),
        )
    }
    factory<SwitchRoutes> {
        SwitchRoutesImpl(
            pinStorageController = get(),
            uiSerializer = get(),
            resourceProvider = get(),
            logController = get(),
        )
    }
    factory<ProfileBlockedInteractor> {
        ProfileBlockedInteractorImpl(active = get(), profiles = get<ProfileCatalog>().profiles, switchRoutes = get())
    }
    factory<ProfileSwitchInteractor> { ProfileSwitchInteractorImpl(switcher = get(), resourceProvider = get()) }
    viewModelOf(::SetupViewModel)
    viewModelOf(::ProfileBlockedViewModel)
    viewModel { params -> ProfileSwitchViewModel(interactor = get(), profileId = params.getOrNull()) }
}

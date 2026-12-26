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

import eu.europa.ec.dashboardfeature.di.provideDashboardInteractor
import eu.europa.ec.dashboardfeature.di.provideSettingsInteractor
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.startupfeature.di.provideSplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.uilogic.config.ConfigUILogic
import eu.europa.ec.uilogic.di.provideConfigUILogic
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.setup.config.VariantConfigUILogic
import gr.grnet.eudiwallet.setup.interactor.AdvancedInteractor
import gr.grnet.eudiwallet.setup.interactor.AdvancedInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.DiagnosticsInteractor
import gr.grnet.eudiwallet.setup.interactor.DiagnosticsInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.LanguageInteractor
import gr.grnet.eudiwallet.setup.interactor.LanguageInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.NotificationsInteractor
import gr.grnet.eudiwallet.setup.interactor.NotificationsInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.ProfilesInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfilesInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.StartGateSplashInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantDashboardInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantSettingsInteractor
import gr.grnet.eudiwallet.setup.ui.about.AboutViewModel
import gr.grnet.eudiwallet.setup.ui.advanced.AdvancedViewModel
import gr.grnet.eudiwallet.setup.ui.blocked.ProfileBlockedViewModel
import gr.grnet.eudiwallet.setup.ui.diagnostics.DiagnosticsViewModel
import gr.grnet.eudiwallet.setup.ui.language.LanguageViewModel
import gr.grnet.eudiwallet.setup.ui.notifications.NotificationsViewModel
import gr.grnet.eudiwallet.setup.ui.profiles.ProfilesViewModel
import org.koin.core.module.dsl.new
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Our platform screens' bindings. Loaded after upstream's modules (hook H3), so the start gate,
 * our menu, our Settings and our UI configuration replace upstream's SplashInteractor,
 * DashboardInteractor, SettingsInteractor and ConfigUILogic bindings (the composition test lists
 * them); each wraps upstream's own, made as upstream's module makes it: `new` finds what upstream's
 * function takes, so a dependency that upstream adds to it changes nothing here. The active profile,
 * the profile switch and the app's language come from upstreamAdapterModule, this build's profiles
 * and tools from the app's wiring.
 */
val setupFeatureModule = module {
    factory<SplashInteractor> {
        StartGateSplashInteractor(
            inner = new(::provideSplashInteractor),
            check = get(),
            active = get(),
            browserListRefill = get(),
        )
    }
    single<ConfigUILogic> { VariantConfigUILogic(base = provideConfigUILogic()) }
    factory<ProfilesInteractor> {
        ProfilesInteractorImpl(
            active = get(),
            profiles = get<ProfileCatalog>().profiles,
            switch = get(),
            serverCheck = get(),
            resourceProvider = get(),
        )
    }
    factory<NotificationsInteractor> { NotificationsInteractorImpl(switch = get()) }
    factory<LanguageInteractor> { LanguageInteractorImpl(appLanguage = get(), resourceProvider = get()) }
    factory<DiagnosticsInteractor> {
        DiagnosticsInteractorImpl(
            active = get(),
            walletCoreConfig = get(),
            strongBoxCheck = get(),
            resourceProvider = get(),
            logController = get(),
        )
    }
    factory<SettingsInteractor> {
        VariantSettingsInteractor(
            base = new(::provideSettingsInteractor),
            appLanguage = get(),
            resourceProvider = get(),
        )
    }
    factory<AdvancedInteractor> {
        AdvancedInteractorImpl(upstream = new(::provideSettingsInteractor), resourceProvider = get())
    }
    factory<DashboardInteractor> {
        VariantDashboardInteractor(
            base = new(::provideDashboardInteractor),
            active = get(),
            tools = get(),
            resourceProvider = get(),
        )
    }
    factory<ProfileBlockedInteractor> {
        ProfileBlockedInteractorImpl(active = get(), profiles = get<ProfileCatalog>().profiles, switch = get())
    }
    factory<ProfileSwitchInteractor> { ProfileSwitchInteractorImpl(switcher = get(), resourceProvider = get()) }
    viewModelOf(::ProfilesViewModel)
    viewModelOf(::AboutViewModel)
    viewModelOf(::AdvancedViewModel)
    viewModelOf(::NotificationsViewModel)
    viewModelOf(::LanguageViewModel)
    viewModelOf(::DiagnosticsViewModel)
    viewModelOf(::ProfileBlockedViewModel)
}

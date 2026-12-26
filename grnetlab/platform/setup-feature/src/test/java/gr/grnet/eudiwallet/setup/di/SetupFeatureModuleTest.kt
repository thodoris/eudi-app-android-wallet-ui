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

import eu.europa.ec.authenticationlogic.controller.session.SessionController
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.businesslogic.controller.storage.PrefKeys
import eu.europa.ec.commonfeature.interactor.BiometricInteractor
import eu.europa.ec.commonfeature.interactor.QuickPinInteractor
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.controller.WalletCoreDCAPIRegistrationController
import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.provider.DCAPISettingProvider
import eu.europa.ec.corelogic.worker.DeferredIssuanceScheduler
import eu.europa.ec.corelogic.worker.WalletWorkScheduler
import eu.europa.ec.dashboardfeature.di.featureDashboardModule
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractorImpl
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractorImpl
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.startupfeature.di.featureStartupModule
import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashInteractorImpl
import eu.europa.ec.uilogic.config.ConfigUILogic
import eu.europa.ec.uilogic.config.ConfigUILogicImpl
import eu.europa.ec.uilogic.di.logicUiModule
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.notices.adapter.NoticesSwitch
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.servercheck.ServerCheck
import gr.grnet.eudiwallet.setup.FakeAppLanguage
import gr.grnet.eudiwallet.setup.FakeProfileSwitcher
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
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractorImpl
import gr.grnet.eudiwallet.setup.interactor.ProfilesInteractor
import gr.grnet.eudiwallet.setup.interactor.StartGateSplashInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantDashboardInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantSettingsInteractor
import gr.grnet.eudiwallet.setup.ui.menu.model.MenuTools
import gr.grnet.eudiwallet.upstream.language.AppLanguage
import gr.grnet.eudiwallet.upstream.profileswitch.BrowserListRefill
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.mock

/** Our modules' bindings, loaded after upstream's as hook H3 loads them. */
class SetupFeatureModuleTest {
    /** The app's catalogue, with a profile of this test only: the screens list what Koin holds. */
    private val catalog = ProfileCatalog(
        profiles = listOf(BuiltInProfiles.UPSTREAM_DEMO, Profile(id = ProfileId("lab-test"), name = "Lab test")),
        default = BuiltInProfiles.UPSTREAM_DEMO,
    )

    /** Closed after each test: a module's single keeps its instance until its application closes. */
    private val app: KoinApplication = koinApplication {
        modules(
            module {
                factory<QuickPinInteractor> { mock() }
                factory<UiSerializer> { mock() }
                factory<ResourceProvider> { mock() }
                factory<WalletCoreDocumentsController> { mock() }
                factory<ConfigLogic> { mock() }
                factory<PrefKeys> { mock() }
                single<StrongBoxCheck> { mock() }
                factory<ServerCheck> { mock() }
                single<NoticesSwitch> { mock() }
                single<ActiveProfile> { ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO) }
                single { catalog }
                single { MenuTools(emptyList()) }
                factory<WalletWorkScheduler> { mock() }
                factory<SessionController> { mock() }
                factory<DeferredIssuanceScheduler> { mock() }
                single<ProfileSwitcher> { FakeProfileSwitcher() }
                single<BrowserListRefill> { mock() }
                single<AppLanguage> { FakeAppLanguage() }
                single<WalletCoreConfig> { mock() }
                factory<BiometricInteractor> { mock() }
                factory<LogController> { mock() }
                factory<DCAPISettingProvider> { mock() }
                factory<WalletCoreDCAPIRegistrationController> { mock() }
            },
            logicUiModule,
            featureStartupModule,
            featureDashboardModule,
            setupFeatureModule,
        )
    }

    @After
    fun close() {
        app.close()
    }

    @Test
    fun `loaded after upstream's module, the start gate wraps upstream's splash interactor`() {
        val interactor = app.koin.get<SplashInteractor>()

        assertTrue(interactor is StartGateSplashInteractor)
        assertTrue((interactor as StartGateSplashInteractor).inner is SplashInteractorImpl)
    }

    @Test
    fun `loaded after upstream's module, our menu wraps upstream's dashboard interactor`() {
        val interactor = app.koin.get<DashboardInteractor>()

        assertTrue(interactor is VariantDashboardInteractor)
        assertTrue((interactor as VariantDashboardInteractor).base is DashboardInteractorImpl)
    }

    @Test
    fun `loaded after upstream's module, our Settings wrap upstream's settings interactor`() {
        val interactor = app.koin.get<SettingsInteractor>()

        assertTrue(interactor is VariantSettingsInteractor)
        assertTrue((interactor as VariantSettingsInteractor).base is SettingsInteractorImpl)
    }

    @Test
    fun `loaded after upstream's module, our UI configuration wraps upstream's`() {
        val config = app.koin.get<ConfigUILogic>()

        assertTrue(config is VariantConfigUILogic)
        assertTrue((config as VariantConfigUILogic).base is ConfigUILogicImpl)
    }

    @Test
    fun `the screens' switch uses the app's switcher`() {
        val interactor = app.koin.get<ProfileSwitchInteractor>()

        interactor.endProcess()

        assertTrue(interactor is ProfileSwitchInteractorImpl)
        assertEquals(listOf("endProcess"), (app.koin.get<ProfileSwitcher>() as FakeProfileSwitcher).calls)
    }

    @Test
    fun `the profiles screen lists the app's catalogue under the active profile`() {
        val profiles = app.koin.get<ProfilesInteractor>().getProfiles()

        assertEquals(listOf("Upstream demo", "Lab test"), profiles.map { it.name })
        assertEquals(listOf(BuiltInProfiles.UPSTREAM_DEMO.name), profiles.filter { it.isActive }.map { it.name })
    }

    @Test
    fun `the notifications, language, advanced and diagnostics screens have their interactors`() {
        assertTrue(app.koin.get<NotificationsInteractor>() is NotificationsInteractorImpl)
        assertTrue(app.koin.get<AdvancedInteractor>() is AdvancedInteractorImpl)
        assertTrue(app.koin.get<LanguageInteractor>() is LanguageInteractorImpl)
        assertTrue(app.koin.get<DiagnosticsInteractor>() is DiagnosticsInteractorImpl)
    }

    @Test
    fun `the blocking screen lists the app's catalogue`() {
        val profiles = app.koin.get<ProfileBlockedInteractor>().getProfiles()

        assertEquals(listOf("Upstream demo", "Lab test"), profiles.map { it.name })
    }
}

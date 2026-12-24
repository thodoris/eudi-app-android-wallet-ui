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

package gr.grnet.eudiwallet.upstream.di

import android.content.Context
import android.content.SharedPreferences
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.controller.WalletCoreLogController
import eu.europa.ec.corelogic.provider.RegistrationCheckProvider
import eu.europa.ec.corelogic.worker.ReIssuanceWorkManager
import eu.europa.ec.corelogic.worker.RevocationWorkManager
import eu.europa.ec.eudi.rqes.core.RqesSigningLogger
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.logging.Logger
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.keyprotection.KeyProtectionState
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.keyprotection.adapter.config.KeyProtectionWalletCoreConfig
import gr.grnet.eudiwallet.keyprotection.adapter.dpop.TeeDpopSecureArea
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.WalletPlace
import gr.grnet.eudiwallet.profile.wallet.WalletFiles
import gr.grnet.eudiwallet.profile.wallet.WalletFolder
import gr.grnet.eudiwallet.upstream.config.ProfileConfigLogic
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import gr.grnet.eudiwallet.upstream.language.AppLanguage
import gr.grnet.eudiwallet.upstream.language.AppLanguageImpl
import gr.grnet.eudiwallet.upstream.logging.CauseLoggingWalletCoreLogController
import gr.grnet.eudiwallet.upstream.profileswitch.AndroidAppRestarter
import gr.grnet.eudiwallet.upstream.profileswitch.AppRestarter
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcherImpl
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome
import gr.grnet.eudiwallet.upstream.storage.ProfileStorageImpl
import gr.grnet.eudiwallet.upstream.work.UnknownProfileWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

class UpstreamAdapterModuleTest {
    /** A phone without StrongBox: the rule keeps upstream's settings, and no check runs. */
    private object NoStrongBoxCheck : StrongBoxCheck {
        override val state = KeyProtectionState(strongBoxDeclared = false, latestResult = null)

        override fun start(again: Boolean): Job = Job().apply { complete() }
    }

    /** A switch that got as far as the restart would end the test's process: this one fails instead. */
    private object RefusingRestarter : AppRestarter {
        override fun restart() {
            error("no restart in these tests")
        }

        override fun end() {
            error("no restart in these tests")
        }
    }

    private val catalog = ProfileCatalog(BuiltInProfiles.ALL, default = BuiltInProfiles.UPSTREAM_DEMO)

    private val editor = mock<SharedPreferences.Editor> {
        on { putString(eq(ProfileStorageImpl.HOME_KEY), any()) } doReturn it
        on { commit() } doReturn true
    }
    private val preferences = mock<SharedPreferences> { on { edit() } doReturn editor }
    private val context = mock<Context> {
        on { getSharedPreferences(ProfileStorageImpl.FILE, Context.MODE_PRIVATE) } doReturn preferences
    }

    /**
     * Koin keeps a single's instance in the definition of its module, which every test shares,
     * until the application that made it is closed.
     */
    private val started = mutableListOf<KoinApplication>()

    @After
    fun closeKoin() {
        started.forEach { it.close() }
    }

    /**
     * Upstream's bindings that the module uses or replaces, then the module, as hook H3 loads it,
     * then [after], which replaces some of ours for a test.
     */
    private fun start(vararg after: Module): Koin = koinApplication {
        androidContext(context)
        modules(
            module {
                single<WalletCoreConfig> { mock() }
                factory<WalletCoreLogController> { mock() }
                factory<LogController> { mock() }
                factory<RegistrationCheckProvider> { mock() }
                factory<ResourceProvider> { mock() }
                factory<RqesSigningLogger> { mock() }
                // This build's profiles, which the app's wiring point binds.
                single { catalog }
                // Key protection's bindings that ours reads (keyProtectionAdapterModule); these
                // tests never make a DPoP key.
                single<StrongBoxCheck> { NoStrongBoxCheck }
                single { TeeDpopSecureArea { error("no DPoP key in these tests") } }
                // Upstream's workers, under their own types, as workerOf binds them.
                factory(named<RevocationWorkManager>()) { revocationWorker }
                factory(named<ReIssuanceWorkManager>()) { reIssuanceWorker }
            },
            upstreamAdapterModule,
            *after,
        )
    }.also { started += it }.koin

    @Test
    fun `the module replaces upstream's WalletCoreConfig with the profile's, under key protection`() {
        val config = start().get<WalletCoreConfig>()

        assertTrue(config is KeyProtectionWalletCoreConfig)
        assertTrue((config as KeyProtectionWalletCoreConfig).inner is ProfileWalletCoreConfig)
    }

    @Test
    fun `the app has one profile switcher`() {
        val koin = start()

        assertTrue(koin.get<ProfileSwitcher>() is ProfileSwitcherImpl)
        assertSame(koin.get<ProfileSwitcher>(), koin.get<ProfileSwitcher>())
    }

    @Test
    fun `the app has one restarter, Android's`() {
        val koin = start()

        assertTrue(koin.get<AppRestarter>() is AndroidAppRestarter)
        assertSame(koin.get<AppRestarter>(), koin.get<AppRestarter>())
    }

    @Test
    fun `the app has one language, changed in one place`() {
        val koin = start()

        assertTrue(koin.get<AppLanguage>() is AppLanguageImpl)
        assertSame(koin.get<AppLanguage>(), koin.get<AppLanguage>())
    }

    @Test
    fun `the module leaves the catalogue of profiles to the wiring point`() {
        assertSame(catalog, start().get<ProfileCatalog>())
    }

    @Test
    fun `the store and the switch rules read the bound catalogue`() = runTest {
        val other = Profile(id = ProfileId("other"), name = "Other")
        val koin = start(
            module {
                single { ProfileCatalog(listOf(other, BuiltInProfiles.UPSTREAM_DEMO), other) }
                single<AppRestarter> { RefusingRestarter }
            },
        )

        assertEquals(ActiveProfile.Known(other), koin.get<ActiveProfile>())
        // Upstream dev is a profile of this build, but not of the bound catalogue.
        assertEquals(
            SwitchOutcome.Refused,
            koin.get<ProfileSwitcher>().switchTo(BuiltInProfiles.UPSTREAM_DEV.id),
        )
    }

    @Test
    fun `the module replaces upstream's ConfigLogic with the profile's`() {
        assertTrue(start().get<ConfigLogic>() is ProfileConfigLogic)
    }

    @Test
    fun `the module replaces upstream's WalletCoreLogController with the one that logs causes`() {
        assertTrue(start().get<WalletCoreLogController>() is CauseLoggingWalletCoreLogController)
    }

    @Test
    fun `an error's causes reach upstream's LogController through the replaced logger`() {
        val logController = mock<LogController>()
        val walletCoreConfig = mock<WalletCoreConfig> {
            on { this.config } doReturn EudiWalletConfig { configureLogging(level = Logger.LEVEL_ERROR) }
        }
        val koin = start(
            module {
                factory { logController }
                single { walletCoreConfig }
            },
        )

        koin.get<WalletCoreLogController>().log(
            Logger.Record(
                level = Logger.LEVEL_ERROR,
                message = "issuance failed",
                thrown = IllegalStateException("Error creating key", IllegalStateException(REASON)),
            ),
        )

        val message = argumentCaptor<() -> String>()
        verify(logController).e(message.capture())
        assertTrue(message.firstValue().contains("Caused by: java.lang.IllegalStateException: $REASON"))
    }

    @Test
    fun `a first start reads the profile once, writes the default and runs with it`() {
        val koin = start()

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), koin.get<ActiveProfile>())
        verify(editor, times(1)).putString(ProfileStorageImpl.HOME_KEY, "upstream-demo")
        verify(editor, times(1)).commit()
    }

    @Test
    fun `the home profile's wallet is in upstream's files`() {
        assertEquals(WalletPlace.Upstream, start().get<WalletPlace>())
    }

    @Test
    fun `an opened profile's wallet is in files of its own, which wallet-core's configuration gets`() {
        whenever(preferences.getString(ProfileStorageImpl.OPEN_KEY, null)) doReturn "upstream-dev"
        val folder = mock<WalletFolder> { on { of(any()) } doReturn WalletFiles(File("d"), File("i"), File("db")) }
        val koin = start(module { single { folder } })

        assertEquals(WalletPlace.Own(BuiltInProfiles.UPSTREAM_DEV.id), koin.get<WalletPlace>())
        koin.get<WalletCoreConfig>()
        verify(folder).of(WalletPlace.Own(BuiltInProfiles.UPSTREAM_DEV.id))
    }

    private val revocationWorker = mock<RevocationWorkManager>()
    private val reIssuanceWorker = mock<ReIssuanceWorkManager>()
    private val workerParameters = mock<WorkerParameters>()

    /** The worker WorkManager gets for [name], asked as Koin's worker factory asks for it. */
    private fun Koin.workerFor(name: String): ListenableWorker =
        get(named(name)) { parametersOf(workerParameters) }

    @Test
    fun `a first start whose write fails runs with the default and logs the failure`() {
        whenever(editor.commit()) doReturn false
        val logController = mock<LogController>()
        val koin = start(module { factory { logController } })

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), koin.get<ActiveProfile>())
        val line = argumentCaptor<() -> String>()
        verify(logController).w(line.capture())
        assertEquals(
            "grnetlab: a write of the profile file failed; the next start tries again: " +
                "java.lang.IllegalStateException: grnetlab: the home profile upstream-demo was not saved",
            line.firstValue(),
        )
    }

    @Test
    fun `under a known profile WorkManager gets upstream's own workers`() {
        val koin = start()

        assertSame(revocationWorker, koin.workerFor(RevocationWorkManager::class.java.name))
        assertSame(reIssuanceWorker, koin.workerFor(ReIssuanceWorkManager::class.java.name))
    }

    @Test
    fun `under a profile this build does not have, upstream's workers do nothing and say so`() = runTest {
        val logController = mock<LogController>()
        val koin = start(
            module {
                single<ActiveProfile> { ActiveProfile.Unknown(ProfileId("gone")) }
                factory { logController }
            },
        )

        listOf(RevocationWorkManager::class, ReIssuanceWorkManager::class).forEach { upstream ->
            val worker = koin.workerFor(upstream.java.name)

            assertTrue(worker is UnknownProfileWorker)
            assertEquals(ListenableWorker.Result.success(), (worker as UnknownProfileWorker).doWork())
        }
        val lines = argumentCaptor<() -> String>()
        verify(logController, times(2)).i(lines.capture())
        assertEquals(
            listOf(
                "grnetlab: RevocationWorkManager skipped: the stored profile gone is not in this build",
                "grnetlab: ReIssuanceWorkManager skipped: the stored profile gone is not in this build",
            ),
            lines.allValues.map { it() },
        )
    }

    private companion object {
        const val REASON = "StrongBox refused the key"
    }
}

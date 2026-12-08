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

package gr.grnet.eudiwallet.keyprotection.adapter.di

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.KeyProtectionPolicy
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRecord
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStorage
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStore
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.keyprotection.adapter.config.KeyProtectionWalletCoreConfig
import gr.grnet.eudiwallet.keyprotection.adapter.dpop.TeeDpopSecureArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class KeyProtectionAdapterModuleTest {
    private val application: Application = RuntimeEnvironment.getApplication()
    private val upstreamConfig = EudiWalletConfig {
        configureDocumentKeyCreation(
            userAuthentication = KeyProtectionPolicy.Disabled,
            strongBox = KeyProtectionPolicy.IfSupported,
            userAuthenticationTimeout = 30.seconds,
        )
    }
    private val upstream = mock<WalletCoreConfig> {
        on { config } doReturn upstreamConfig
        on { issuersConfig } doReturn emptyList()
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

    /** The app's context with a PackageManager that declares StrongBox or not. */
    private fun phone(strongBoxDeclared: Boolean): Context {
        val packageManager = mock<PackageManager> {
            on { hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE) } doReturn strongBoxDeclared
        }
        return object : ContextWrapper(application) {
            override fun getPackageManager(): PackageManager = packageManager
        }
    }

    /** Key protection's module on [phone], with upstream's LogController, and our binding's outer layer. */
    private fun start(strongBoxDeclared: Boolean): Koin {
        return koinApplication {
            androidContext(phone(strongBoxDeclared))
            modules(
                module { factory<LogController> { mock() } },
                keyProtectionAdapterModule,
                module { single<WalletCoreConfig> { keyProtected(upstream) } },
            )
        }.also { started += it }.koin
    }

    @Test
    fun `every binding resolves without starting the check`() {
        val koin = start(strongBoxDeclared = true)

        assertNotNull(koin.get<StrongBoxCheckStore>())
        assertNotNull(koin.get<TeeDpopSecureArea>())
        assertTrue(koin.get<StrongBoxCheck>().state.strongBoxDeclared)
        assertEquals(StrongBoxCheckRecord(), koin.get<StrongBoxCheckStorage>().read())
    }

    @Test
    fun `our binding's outer layer wraps the layer it is given`() {
        val config = start(strongBoxDeclared = true).get<WalletCoreConfig>()

        assertTrue(config is KeyProtectionWalletCoreConfig)
        assertSame(upstream, (config as KeyProtectionWalletCoreConfig).inner)
    }

    @Test
    fun `on a phone that declares StrongBox, before any check the document keys go to the TEE`() {
        val koin = start(strongBoxDeclared = true)

        assertNull(koin.get<StrongBoxCheck>().state.latestResult)
        assertEquals(KeyProtectionPolicy.Disabled, koin.get<WalletCoreConfig>().config.strongBoxPolicy)
    }

    @Test
    fun `on a phone without StrongBox upstream's settings stay`() {
        val koin = start(strongBoxDeclared = false)

        assertEquals(KeyProtectionPolicy.IfSupported, koin.get<WalletCoreConfig>().config.strongBoxPolicy)
    }

    @Test
    fun `the check's scope is app-wide, on IO`() {
        val scope = keyProtectionScope()

        assertSame(Dispatchers.IO, scope.coroutineContext[ContinuationInterceptor])
        assertTrue(scope.coroutineContext[Job]?.isActive == true)
    }
}

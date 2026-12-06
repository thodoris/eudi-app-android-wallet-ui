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
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.provider.RegistrationCheckProvider
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import gr.grnet.eudiwallet.upstream.storage.ProfileStorageImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class UpstreamAdapterModuleTest {
    private val editor = mock<SharedPreferences.Editor> {
        on { putString(ProfileStorageImpl.KEY, "upstream-demo") } doReturn it
        on { commit() } doReturn true
    }
    private val preferences = mock<SharedPreferences> { on { edit() } doReturn editor }
    private val context = mock<Context> {
        on { getSharedPreferences(ProfileStorageImpl.FILE, Context.MODE_PRIVATE) } doReturn preferences
    }

    /** Upstream's bindings that the module uses or replaces, then the module, as hook H3 loads it. */
    private fun start(): Koin = koinApplication {
        androidContext(context)
        modules(
            module {
                single<WalletCoreConfig> { mock() }
                factory<RegistrationCheckProvider> { mock() }
                factory<ResourceProvider> { mock() }
            },
            upstreamAdapterModule,
        )
    }.koin

    @Test
    fun `the module replaces upstream's WalletCoreConfig with the profile's`() {
        assertTrue(start().get<WalletCoreConfig>() is ProfileWalletCoreConfig)
    }

    @Test
    fun `a first start reads the profile once, writes the default and runs with it`() {
        val koin = start()

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), koin.get<ActiveProfile>())
        verify(editor, times(1)).putString(ProfileStorageImpl.KEY, "upstream-demo")
        verify(editor, times(1)).commit()
    }
}

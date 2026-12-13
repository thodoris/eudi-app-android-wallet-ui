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
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.businesslogic.di.provideConfigLogic
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.controller.WalletCoreLogController
import eu.europa.ec.corelogic.di.provideWalletCoreConfig
import eu.europa.ec.corelogic.di.provideWalletCoreLogController
import eu.europa.ec.corelogic.worker.ReIssuanceWorkManager
import eu.europa.ec.corelogic.worker.RevocationWorkManager
import gr.grnet.eudiwallet.keyprotection.adapter.di.keyProtected
import gr.grnet.eudiwallet.profile.ProfileStorage
import gr.grnet.eudiwallet.profile.ProfileStore
import gr.grnet.eudiwallet.upstream.config.ProfileConfigLogic
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import gr.grnet.eudiwallet.upstream.logging.CauseLoggingWalletCoreLogController
import gr.grnet.eudiwallet.upstream.storage.ProfileStorageImpl
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Loaded after upstream's modules (hook H3), so its WalletCoreConfig, ConfigLogic and
 * WalletCoreLogController replace upstream's bindings, and so does the binding through which
 * WorkManager makes each of upstream's two workers (the composition test lists them all). The
 * WalletCoreConfig is upstream's under the active profile, under key protection
 * (keyProtectionAdapterModule); the ConfigLogic is upstream's under the active profile. The
 * active profile is read once, when Koin starts; under one this build does not have, upstream's
 * workers do nothing.
 */
val upstreamAdapterModule = module {
    single<ProfileStorage> {
        ProfileStorageImpl(androidContext().getSharedPreferences(ProfileStorageImpl.FILE, Context.MODE_PRIVATE))
    }
    single(createdAtStart = true) { ProfileStore(get()).active() }
    single<WalletCoreConfig> {
        keyProtected(ProfileWalletCoreConfig(base = provideWalletCoreConfig(get(), get()), active = get()))
    }
    single<ConfigLogic> { ProfileConfigLogic(base = provideConfigLogic(androidContext(), get()), active = get()) }
    factory<WalletCoreLogController> {
        val logController = get<LogController>()
        val config = get<WalletCoreConfig>()
        CauseLoggingWalletCoreLogController { provideWalletCoreLogController(logController, config) }
    }
    upstreamWorkerOnlyUnderAKnownProfile<RevocationWorkManager>()
    upstreamWorkerOnlyUnderAKnownProfile<ReIssuanceWorkManager>()
}

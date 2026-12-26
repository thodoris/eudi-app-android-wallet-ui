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

package gr.grnet.eudiwallet.profile.wallet.di

import eu.europa.ec.corelogic.controller.WalletCoreResetController
import eu.europa.ec.corelogic.di.provideWalletCoreResetController
import eu.europa.ec.storagelogic.di.provideAppDatabase
import eu.europa.ec.storagelogic.service.DatabaseService
import gr.grnet.eudiwallet.notices.adapter.StatusNotices
import gr.grnet.eudiwallet.profile.wallet.AllWalletsResetController
import gr.grnet.eudiwallet.profile.wallet.ProfileDatabaseContext
import gr.grnet.eudiwallet.profile.wallet.WalletEraser
import gr.grnet.eudiwallet.profile.wallet.WalletFolder
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import org.multipaz.context.initializeApplication
import org.multipaz.securearea.AndroidKeystoreSecureArea

/**
 * Loaded after upstream's modules (hook H3): upstream's database is opened from the open
 * profile's files, and its reset empties every profile. Which wallet is open (WalletPlace) comes
 * from upstreamAdapterModule.
 */
val profileWalletAdapterModule = module {
    single { WalletFolder(androidContext()) }
    single<DatabaseService> {
        provideAppDatabase(ProfileDatabaseContext(androidContext(), folder = get(), open = get()), get(), get())
    }
    factory {
        val context = androidContext()
        WalletEraser(
            folder = get(),
            open = get(),
            secureArea = { storage ->
                initializeApplication(context.applicationContext)
                AndroidKeystoreSecureArea.create(storage)
            },
        )
    }
    factory<WalletCoreResetController> {
        AllWalletsResetController(
            eraseClosedWallets = get<WalletEraser>()::eraseClosedWallets,
            upstream = {
                provideWalletCoreResetController(
                    androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
                )
            },
            removeNotices = { get<StatusNotices>().removeAll() },
            resourceProvider = get(),
            logController = get(),
        )
    }
}

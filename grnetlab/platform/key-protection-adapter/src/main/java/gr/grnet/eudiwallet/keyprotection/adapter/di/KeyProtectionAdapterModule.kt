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

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.config.WalletCoreConfig
import gr.grnet.eudiwallet.keyprotection.KeyProtectionRule
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStorage
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStore
import gr.grnet.eudiwallet.keyprotection.adapter.check.MultipazKeyProbe
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheckImpl
import gr.grnet.eudiwallet.keyprotection.adapter.config.KeyProtectionWalletCoreConfig
import gr.grnet.eudiwallet.keyprotection.adapter.dpop.TeeDpopSecureArea
import gr.grnet.eudiwallet.keyprotection.adapter.storage.StrongBoxCheckStorageImpl
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope
import org.koin.dsl.module

/**
 * Key protection's bindings. Nothing here runs at Koin start: the check starts from the start
 * gate, and the configuration reads the check's state only when the wallet reads it.
 */
val keyProtectionAdapterModule = module {
    single<StrongBoxCheckStorage> {
        StrongBoxCheckStorageImpl(
            androidContext().getSharedPreferences(StrongBoxCheckStorageImpl.FILE, Context.MODE_PRIVATE),
        )
    }
    single { StrongBoxCheckStore(get(), osBuild = Build.FINGERPRINT) }
    single<StrongBoxCheck> {
        val context = androidContext()
        val logController = get<LogController>()
        StrongBoxCheckImpl(
            store = get(),
            strongBoxDeclared = context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE),
            makeProbe = { MultipazKeyProbe.create(context) },
            log = { line -> logController.i { line } },
            scope = keyProtectionScope(),
        )
    }
    single {
        val context = androidContext()
        TeeDpopSecureArea { TeeDpopSecureArea.walletCoreDpopSecureArea(context) }
    }
}

/** The check's scope: app-wide, never cancelled, on IO (a keystore call blocks its thread). */
fun keyProtectionScope(dispatcher: CoroutineDispatcher = Dispatchers.IO): CoroutineScope =
    CoroutineScope(SupervisorJob() + dispatcher)

/** [inner] under key protection: the outer layer of our one WalletCoreConfig binding. */
fun Scope.keyProtected(inner: WalletCoreConfig): WalletCoreConfig {
    val check = get<StrongBoxCheck>()
    return KeyProtectionWalletCoreConfig(
        inner = inner,
        placement = { KeyProtectionRule.placement(check.state) },
        teeDpopSecureArea = get<TeeDpopSecureArea>(),
    )
}

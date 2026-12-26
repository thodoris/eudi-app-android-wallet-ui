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

package gr.grnet.eudiwallet.notices.adapter.di

import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.controller.WalletResetStatus
import eu.europa.ec.corelogic.extension.localizedName
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.storagelogic.dao.RevokedDocumentDao
import eu.europa.ec.storagelogic.di.provideRevokedDocumentDao
import gr.grnet.eudiwallet.notices.adapter.AndroidNoticesSwitch
import gr.grnet.eudiwallet.notices.adapter.AndroidStatusNotices
import gr.grnet.eudiwallet.notices.adapter.NoticesSwitch
import gr.grnet.eudiwallet.notices.adapter.StatusNotices
import gr.grnet.eudiwallet.notices.adapter.TellingRevokedDocumentDao
import gr.grnet.eudiwallet.profile.ActiveProfile
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Loaded after upstream's modules (hook H3), so its RevokedDocumentDao replaces upstream's: the one
 * of the open profile's database, which it is made from. The documents controller is asked for at each
 * change and not kept: a kept one stays with the wallet it opened first, and it takes this DAO itself.
 */
val noticesAdapterModule = module {
    single<StatusNotices> {
        AndroidStatusNotices(
            context = androidContext(),
            profileName = (get<ActiveProfile>() as? ActiveProfile.Known)?.profile?.name,
        )
    }
    single<NoticesSwitch> { AndroidNoticesSwitch(androidContext()) }
    single<RevokedDocumentDao> {
        val resetStatus = get<WalletResetStatus>()
        TellingRevokedDocumentDao(
            upstream = provideRevokedDocumentDao(get()),
            nameOf = { documentId ->
                get<WalletCoreDocumentsController>().getDocumentById(documentId)
                    ?.localizedName(get<ResourceProvider>().getLocale())
            },
            isResetting = { resetStatus.isResetting.value },
            notices = get(),
            logController = get(),
        )
    }
}

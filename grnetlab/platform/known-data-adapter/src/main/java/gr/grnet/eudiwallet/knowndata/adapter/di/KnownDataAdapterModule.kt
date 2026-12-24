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

package gr.grnet.eudiwallet.knowndata.adapter.di

import gr.grnet.eudiwallet.knowndata.adapter.RequestHistory
import gr.grnet.eudiwallet.knowndata.adapter.RequestHistoryImpl
import gr.grnet.eudiwallet.knowndata.adapter.SharingHistory
import gr.grnet.eudiwallet.knowndata.adapter.SharingHistoryImpl
import org.koin.dsl.module

/** Reads upstream's history; replaces none of upstream's bindings. */
val knownDataAdapterModule = module {
    factory<RequestHistory> { RequestHistoryImpl(transactionLog = get()) }
    factory<SharingHistory> { SharingHistoryImpl(requests = get()) }
}

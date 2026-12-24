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

package gr.grnet.eudiwallet.knowndata.di

import gr.grnet.eudiwallet.knowndata.interactor.ExplanationInteractor
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationInteractorImpl
import gr.grnet.eudiwallet.knowndata.interactor.KnownDataInteractor
import gr.grnet.eudiwallet.knowndata.interactor.KnownDataInteractorImpl
import gr.grnet.eudiwallet.knowndata.ui.explanation.ExplanationViewModel
import gr.grnet.eudiwallet.knowndata.ui.parties.KnownPartiesViewModel
import gr.grnet.eudiwallet.knowndata.ui.party.KnownPartyViewModel
import gr.grnet.eudiwallet.knowndata.ui.requests.RequestsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * The screens "What they know about me" and "Explain what just happened"; the
 * history comes from knownDataAdapterModule.
 */
val knownDataFeatureModule = module {
    factory<KnownDataInteractor> {
        KnownDataInteractorImpl(history = get(), resourceProvider = get(), logController = get())
    }
    factory<ExplanationInteractor> {
        ExplanationInteractorImpl(history = get(), resourceProvider = get(), logController = get())
    }
    viewModelOf(::KnownPartiesViewModel)
    viewModelOf(::KnownPartyViewModel)
    viewModelOf(::ExplanationViewModel)
    viewModelOf(::RequestsViewModel)
}

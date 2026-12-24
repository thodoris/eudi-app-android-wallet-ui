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

package gr.grnet.eudiwallet.demos.di

import gr.grnet.eudiwallet.demos.interactor.DemoWriter
import gr.grnet.eudiwallet.demos.interactor.DemosInteractor
import gr.grnet.eudiwallet.demos.interactor.DemosInteractorImpl
import gr.grnet.eudiwallet.demos.ui.demo.DemoViewModel
import gr.grnet.eudiwallet.demos.ui.demos.DemosViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * The demos' screens. This build's demos and where they lead come from the app's wiring, the
 * wallet's state from demosAdapterModule.
 */
val demosFeatureModule = module {
    factory { DemoWriter(profiles = get(), links = get(), serializer = get(), resourceProvider = get()) }
    factory<DemosInteractor> {
        DemosInteractorImpl(
            catalog = get(),
            wallet = get(),
            writer = get(),
            resourceProvider = get(),
            logController = get(),
        )
    }
    viewModelOf(::DemosViewModel)
    viewModelOf(::DemoViewModel)
}

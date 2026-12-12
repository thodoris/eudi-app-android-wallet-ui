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

import androidx.work.ListenableWorker
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.upstream.work.UnknownProfileWorker
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named

/**
 * Replaces the binding through which WorkManager makes upstream's worker [W]: Koin's worker
 * factory asks for a `ListenableWorker` named after the worker's class. Under a known profile it
 * gives upstream's own definition of [W], still bound under its own type, with the same worker
 * parameters, so no constructor of upstream's is copied; under an unknown one, an
 * [UnknownProfileWorker]. The worker runs without the splash, after an update even before the
 * app is opened, so the start gate cannot stop it.
 */
internal inline fun <reified W : ListenableWorker> Module.upstreamWorkerOnlyUnderAKnownProfile() {
    factory<ListenableWorker>(named<W>()) { params ->
        when (val active = get<ActiveProfile>()) {
            is ActiveProfile.Known -> get<W>(named<W>()) { params }
            is ActiveProfile.Unknown -> UnknownProfileWorker(
                appContext = androidContext(),
                params = params.get(),
                skipped = W::class.java.simpleName,
                storedProfile = active.id,
                logController = get(),
            )
        }
    }
}

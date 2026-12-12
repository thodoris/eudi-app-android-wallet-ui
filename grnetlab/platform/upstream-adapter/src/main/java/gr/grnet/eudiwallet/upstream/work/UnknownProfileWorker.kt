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

package gr.grnet.eudiwallet.upstream.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import eu.europa.ec.businesslogic.controller.log.LogController
import gr.grnet.eudiwallet.profile.ProfileId

/**
 * Runs instead of one of upstream's background workers while the stored profile is one this
 * build does not have: it does none of the work, logs one line and succeeds. Nothing is
 * cancelled: periodic work stays scheduled and runs as upstream's again once a build with the
 * profile is back; a one-time run, such as the revocation check the dashboard asks for once per
 * process, is skipped.
 */
internal class UnknownProfileWorker(
    appContext: Context,
    params: WorkerParameters,
    private val skipped: String,
    private val storedProfile: ProfileId,
    private val logController: LogController,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        logController.i { "grnetlab: $skipped skipped: the stored profile ${storedProfile.value} is not in this build" }
        return Result.success()
    }
}

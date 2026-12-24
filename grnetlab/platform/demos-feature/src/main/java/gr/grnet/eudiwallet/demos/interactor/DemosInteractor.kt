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

package gr.grnet.eudiwallet.demos.interactor

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.demos.DemoCatalog
import gr.grnet.eudiwallet.demos.R
import gr.grnet.eudiwallet.demos.adapter.WalletState
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.model.DemoUi
import gr.grnet.eudiwallet.demos.readiness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DemoPartialState {
    data class Success(val demo: DemoUi) : DemoPartialState

    /** This build has no demo with the id. */
    data object NotFound : DemoPartialState
    data class Failure(val error: String) : DemoPartialState
}

/** What the demos' screens show. */
interface DemosInteractor {
    /** The demos of this build, in their order. */
    fun getDemos(): List<DemoRowUi>

    /** The demo with this [id], its preparations ticked from the wallet as it is now. */
    suspend fun getDemo(id: String): DemoPartialState

    /** What to show when no app of the phone could open the page at [address]. */
    fun pageNotOpened(address: String): String
}

/** Nothing about a demo is stored: its ticks come from [wallet] at each call (grnetlab/docs/adr/0016-*). */
class DemosInteractorImpl(
    private val catalog: DemoCatalog,
    private val wallet: WalletState,
    private val writer: DemoWriter,
    private val resourceProvider: ResourceProvider,
    private val logController: LogController,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : DemosInteractor {
    override fun getDemos(): List<DemoRowUi> = catalog.demos.map(writer::row)

    override suspend fun getDemo(id: String): DemoPartialState {
        val demo = catalog.find(id) ?: return DemoPartialState.NotFound
        return withContext(dispatcher) {
            runCatching { writer.write(demo, demo.readiness(wallet.read())) }.fold(
                onSuccess = { DemoPartialState.Success(it) },
                onFailure = { DemoPartialState.Failure(readFailure(it)) },
            )
        }
    }

    override fun pageNotOpened(address: String): String =
        resourceProvider.getString(R.string.grnetlab_demos_page_not_opened, address)

    /** The log gets the cause. */
    private fun readFailure(error: Throwable): String {
        if (error is CancellationException) throw error
        logController.e { "grnetlab: a demo could not read the wallet's documents: ${error.stackTraceToString()}" }
        return "${resourceProvider.genericErrorMessage()} (${error::class.simpleName}: ${error.message})"
    }
}

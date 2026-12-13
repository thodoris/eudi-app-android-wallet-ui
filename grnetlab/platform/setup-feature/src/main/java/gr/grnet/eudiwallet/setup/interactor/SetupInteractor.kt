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

package gr.grnet.eudiwallet.setup.interactor

import androidx.annotation.StringRes
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.keyprotection.KeyProtectionRule
import gr.grnet.eudiwallet.keyprotection.KeyStorage
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface AboutWalletPartialState {
    data class Success(val about: AboutWalletUi) : AboutWalletPartialState
    data class Failure(val error: String) : AboutWalletPartialState
}

/** What the setup screen shows. */
interface SetupInteractor {
    /** The profiles of this build, in their order, the active one marked. */
    fun getProfiles(): List<ProfileUi>

    /** The card "About this wallet", read from the configuration the wallet uses. */
    suspend fun getAboutWallet(): AboutWalletPartialState

    /**
     * "Check again": runs the StrongBox check again and returns the card once it has finished.
     * Leaving the screen stops only the wait; the check itself finishes in its own scope.
     */
    suspend fun checkKeysAgain(): AboutWalletPartialState

    /** The way into the switch to [profileId], once the user has confirmed it (SwitchRoutes). */
    suspend fun getSwitchRoute(profileId: String): String
}

/**
 * [profiles]: the profiles compiled into the app; [active]: the one this process runs with;
 * [walletCoreConfig]: our one binding (key protection around the profile around upstream's), so
 * the card shows what the wallet uses. Reads the check's record off the main thread. A card that
 * cannot be read goes to [logController] with its stack trace (upstream's LogController.e(Throwable)
 * keeps only the message).
 */
class SetupInteractorImpl(
    private val active: ActiveProfile,
    private val profiles: List<Profile>,
    private val walletCoreConfig: WalletCoreConfig,
    private val strongBoxCheck: StrongBoxCheck,
    private val resourceProvider: ResourceProvider,
    private val logController: LogController,
    private val switchRoutes: SwitchRoutes,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SetupInteractor {
    override fun getProfiles(): List<ProfileUi> = profiles.map { profile ->
        ProfileUi(id = profile.id.value, name = profile.name, isActive = profile.id == active.id)
    }

    override suspend fun getAboutWallet(): AboutWalletPartialState = withContext(dispatcher) {
        runCatching { readAboutWallet() }.fold(
            onSuccess = { AboutWalletPartialState.Success(it) },
            onFailure = { error ->
                if (error is CancellationException) throw error
                logController.e {
                    "grnetlab: the card \"About this wallet\" could not be read: ${error.stackTraceToString()}"
                }
                AboutWalletPartialState.Failure(
                    "${resourceProvider.genericErrorMessage()} (${error::class.simpleName}: ${error.message})",
                )
            },
        )
    }

    override suspend fun checkKeysAgain(): AboutWalletPartialState {
        strongBoxCheck.start(again = true).join()
        return getAboutWallet()
    }

    override suspend fun getSwitchRoute(profileId: String): String =
        switchRoutes.routeTo(profileId, lockedStart = false, back = GrnetlabScreens.Setup)

    private fun readAboutWallet(): AboutWalletUi {
        val keys = strongBoxCheck.state
        return AboutWalletUi(
            activeProfile = profiles.find { it.id == active.id }?.name ?: active.id.value,
            issuers = walletCoreConfig.issuersConfig.sortedBy { it.order }.map { it.issuerUrl },
            walletProviderHost = walletCoreConfig.walletProviderHost,
            newKeys = resourceProvider.getString(KeyProtectionRule.storage(keys).text),
            canCheckKeysAgain = keys.strongBoxDeclared,
        )
    }

    @get:StringRes
    private val KeyStorage.text: Int
        get() = when (this) {
            KeyStorage.STRONGBOX -> R.string.grnetlab_setup_keys_strongbox
            KeyStorage.STRONGBOX_CHECK_INCONCLUSIVE -> R.string.grnetlab_setup_keys_strongbox_inconclusive
            KeyStorage.TEE_CHECK_FAILED -> R.string.grnetlab_setup_keys_tee_check_failed
            KeyStorage.TEE_NOT_CHECKED_YET -> R.string.grnetlab_setup_keys_tee_not_checked_yet
            KeyStorage.TEE_NO_STRONGBOX -> R.string.grnetlab_setup_keys_tee_no_strongbox
        }
}

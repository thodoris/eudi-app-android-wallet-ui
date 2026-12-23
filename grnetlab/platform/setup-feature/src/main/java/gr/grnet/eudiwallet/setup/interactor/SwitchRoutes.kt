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

import eu.europa.ec.authenticationlogic.controller.storage.PinStorageController
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.commonfeature.config.BiometricMode
import eu.europa.ec.commonfeature.config.BiometricUiConfig
import eu.europa.ec.commonfeature.config.OnBackNavigationConfig
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.config.ConfigNavigation
import eu.europa.ec.uilogic.config.NavigationType
import eu.europa.ec.uilogic.navigation.CommonScreens
import eu.europa.ec.uilogic.navigation.Screen
import eu.europa.ec.uilogic.navigation.helper.generateComposableArguments
import eu.europa.ec.uilogic.navigation.helper.generateComposableNavigationLink
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import kotlinx.coroutines.CancellationException
import eu.europa.ec.resourceslogic.R as UpstreamR

sealed interface SwitchRoutePartialState {
    data class Success(val route: String) : SwitchRoutePartialState

    /** Nothing was changed; the screen that asked shows [error] and stays. */
    data class Failure(val error: String) : SwitchRoutePartialState
}

/** The way into the switch step, once the user has confirmed the switch. */
interface SwitchRoutes {
    /**
     * The route to the switch to [profileId]. [lockedStart]: from the blocking screen, where the
     * wallet is still locked from its start: the PIN check also unlocks the session, which the
     * switcher requires; it reaches only the switch step, which ends in a restart, so upstream's
     * login-only checks (the device lock) are not run. [back]: where back on the PIN screen returns.
     * A failure when the phone cannot say whether the wallet has a PIN, or the PIN screen cannot be
     * configured: the PIN check is never skipped.
     */
    suspend fun routeTo(profileId: String, lockedStart: Boolean, back: Screen): SwitchRoutePartialState
}

/**
 * Upstream's PIN screen first when the wallet has a PIN, as upstream's reset asks for it
 * (SettingsViewModel), with the step taking its place on success; with no PIN, nothing to
 * protect, the step itself. Profile ids go into the route as they are: the catalogue allows only
 * lowercase words and hyphens (ProfileCatalog). A failure goes to [logController] with its stack
 * trace; the text is the one the switch step shows when a switch cannot start.
 */
class SwitchRoutesImpl(
    private val pinStorageController: PinStorageController,
    private val uiSerializer: UiSerializer,
    private val resourceProvider: ResourceProvider,
    private val logController: LogController,
) : SwitchRoutes {
    override suspend fun routeTo(profileId: String, lockedStart: Boolean, back: Screen): SwitchRoutePartialState =
        runCatching { route(profileId, lockedStart, back) }.fold(
            onSuccess = { SwitchRoutePartialState.Success(it) },
            onFailure = { error ->
                if (error is CancellationException) throw error
                logController.e {
                    "grnetlab: the switch to the profile $profileId could not start: ${error.stackTraceToString()}"
                }
                SwitchRoutePartialState.Failure(
                    "${resourceProvider.getString(R.string.grnetlab_switch_failed_before_reset)} " +
                        "(${error::class.simpleName}: ${error.message})",
                )
            },
        )

    private suspend fun route(profileId: String, lockedStart: Boolean, back: Screen): String {
        val arguments = mapOf(GrnetlabScreens.PROFILE_ID to profileId)
        if (!pinStorageController.hasPin()) {
            return generateComposableNavigationLink(
                GrnetlabScreens.ProfileSwitch,
                generateComposableArguments(arguments),
            )
        }
        val pinCheck = BiometricUiConfig(
            mode = BiometricMode.Default(
                descriptionWhenBiometricsEnabled = resourceProvider.getString(R.string.grnetlab_switch_pin_biometrics),
                descriptionWhenBiometricsNotEnabled = resourceProvider.getString(R.string.grnetlab_switch_pin),
                textAbovePin = resourceProvider.getString(UpstreamR.string.biometric_default_mode_text_above_pin_field),
            ),
            isPreAuthorization = lockedStart,
            shouldInitializeBiometricAuthOnCreate = true,
            onSuccessNavigation = ConfigNavigation(
                navigationType = NavigationType.PushScreen(
                    screen = GrnetlabScreens.ProfileSwitch,
                    arguments = arguments,
                ),
            ),
            onBackNavigationConfig = OnBackNavigationConfig(
                onBackNavigation = ConfigNavigation(navigationType = NavigationType.PopTo(back)),
                hasToolbarBackIcon = true,
            ),
        )
        val serialized = checkNotNull(uiSerializer.toBase64(pinCheck, BiometricUiConfig.Parser)) {
            "the PIN screen's configuration could not be serialised"
        }
        return generateComposableNavigationLink(
            CommonScreens.Biometric,
            generateComposableArguments(mapOf(BiometricUiConfig.serializedKeyName to serialized)),
        )
    }
}

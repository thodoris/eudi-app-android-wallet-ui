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
import eu.europa.ec.resourceslogic.R as UpstreamR

/**
 * The way into the switch step, once the user has confirmed the switch: upstream's PIN screen
 * first when the wallet has a PIN, as upstream's reset asks for it (SettingsViewModel), with the
 * step taking its place on success; with no PIN, nothing to protect, the step itself. Profile ids
 * are lowercase words and hyphens, so they go into the route as they are.
 */
class SwitchRoutes(
    private val pinStorageController: PinStorageController,
    private val uiSerializer: UiSerializer,
    private val resourceProvider: ResourceProvider,
) {
    /**
     * [lockedStart]: from the blocking screen, where the wallet is still locked from its start, so
     * the PIN screen also unlocks it, as upstream's login does. [back]: where back on the PIN
     * screen returns.
     */
    suspend fun to(profileId: String, lockedStart: Boolean, back: Screen): String {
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
        val serialized = uiSerializer.toBase64(pinCheck, BiometricUiConfig.Parser).orEmpty()
        return generateComposableNavigationLink(
            CommonScreens.Biometric,
            generateComposableArguments(mapOf(BiometricUiConfig.serializedKeyName to serialized)),
        )
    }
}

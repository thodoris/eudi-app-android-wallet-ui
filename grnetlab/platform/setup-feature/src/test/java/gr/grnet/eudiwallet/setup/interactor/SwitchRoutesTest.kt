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
import eu.europa.ec.commonfeature.config.BiometricUiConfig
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.config.NavigationType
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.onBlocking
import org.mockito.kotlin.verify

class SwitchRoutesTest {
    private var hasPin = true
    private val pins = mock<PinStorageController> { onBlocking { hasPin() } doAnswer { hasPin } }
    private val serializer = mock<UiSerializer> {
        on { toBase64(any<BiometricUiConfig>(), any()) } doReturn "PINCONFIG"
    }
    private val resources = mock<ResourceProvider> { on { getString(any()) } doReturn "text" }
    private val routes = SwitchRoutesImpl(pins, serializer, resources)

    /** The PIN screen's configuration that [route] serialised. */
    private fun pinCheck(): BiometricUiConfig {
        val config = argumentCaptor<BiometricUiConfig>()
        verify(serializer).toBase64(config.capture(), any())
        return config.firstValue
    }

    @Test
    fun `without a PIN the way in is the switch step itself`() = runTest {
        hasPin = false

        val route = routes.routeTo("upstream-dev", lockedStart = false, back = GrnetlabScreens.Setup)

        assertEquals("GRNETLAB_PROFILE_SWITCH?profileId=upstream-dev", route)
        verify(serializer, never()).toBase64(any<BiometricUiConfig>(), any())
    }

    @Test
    fun `with a PIN the way in is upstream's PIN screen, which the switch step replaces`() = runTest {
        val route = routes.routeTo("upstream-dev", lockedStart = false, back = GrnetlabScreens.Setup)

        assertEquals("BIOMETRIC?biometricConfig=PINCONFIG", route)
        val config = pinCheck()
        val toTheStep = NavigationType.PushScreen(
            screen = GrnetlabScreens.ProfileSwitch,
            arguments = mapOf(GrnetlabScreens.PROFILE_ID to "upstream-dev"),
        )
        assertEquals(toTheStep, config.onSuccessNavigation.navigationType)
        assertEquals(
            NavigationType.PopTo(GrnetlabScreens.Setup),
            config.onBackNavigationConfig.onBackNavigation?.navigationType,
        )
        assertTrue(config.onBackNavigationConfig.isBackable)
    }

    @Test
    fun `from an unlocked wallet the PIN screen only checks, as upstream's reset`() = runTest {
        routes.routeTo("upstream-dev", lockedStart = false, back = GrnetlabScreens.Setup)

        assertFalse(pinCheck().isPreAuthorization)
    }

    @Test
    fun `from a locked start the PIN screen also unlocks the session, for the switch step`() = runTest {
        routes.routeTo("upstream-dev", lockedStart = true, back = GrnetlabScreens.ProfileBlocked)

        assertTrue(pinCheck().isPreAuthorization)
        assertEquals(
            NavigationType.PopTo(GrnetlabScreens.ProfileBlocked),
            pinCheck().onBackNavigationConfig.onBackNavigation?.navigationType,
        )
    }
}

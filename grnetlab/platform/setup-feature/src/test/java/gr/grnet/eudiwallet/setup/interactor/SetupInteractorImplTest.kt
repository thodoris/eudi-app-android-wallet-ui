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

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.keyprotection.KeyProtectionState
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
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
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SetupInteractorImplTest {
    private val routes = mock<SwitchRoutes> {
        on {
            routeTo(any(), any(), any())
        } doAnswer {
            SwitchRoutePartialState.Success("route to ${it.arguments[0]}, locked start ${it.arguments[1]}")
        }
    }

    /** A check whose job the test finishes; "Check again" records its calls. */
    private class FakeCheck(override var state: KeyProtectionState) : StrongBoxCheck {
        val job: CompletableJob = Job()
        val starts = mutableListOf<Boolean>()

        override fun start(again: Boolean): Job {
            starts += again
            return job
        }
    }

    private val first = Profile(id = ProfileId("first"), name = "First")
    private val second = Profile(id = ProfileId("second"), name = "Second")

    private val resources = mock<ResourceProvider> {
        on { getString(any<Int>()) } doAnswer { "text ${it.getArgument<Int>(0)}" }
        on { genericErrorMessage() } doReturn "Something went wrong"
    }

    /** Upstream's order, not the list's, decides the card's order. */
    private val issuers = listOf(
        issuer("https://second.example", order = 1),
        issuer("https://first.example", order = 0),
    )

    private val config = mock<WalletCoreConfig> {
        on { issuersConfig } doReturn issuers
        on { walletProviderHost } doReturn "https://provider.example"
    }

    private val passed = KeyProtectionState(strongBoxDeclared = true, latestResult = StrongBoxCheckResult.PASSED)

    @Test
    fun `the profiles keep their order and only the active one is marked`() {
        val interactor = interactor(active = ActiveProfile.Known(second))

        assertEquals(
            listOf(
                ProfileUi(id = "first", name = "First", isActive = false),
                ProfileUi(id = "second", name = "Second", isActive = true),
            ),
            interactor.getProfiles(),
        )
    }

    @Test
    fun `under a stored id this build does not have, no profile is marked`() {
        val interactor = interactor(active = ActiveProfile.Unknown(ProfileId("gone")))

        assertEquals(listOf(false, false), interactor.getProfiles().map { it.isActive })
    }

    @Test
    fun `the card shows the wallet's configuration and where new keys go`() = runTest {
        val about = interactor(check = FakeCheck(passed), scope = this).getAboutWallet()

        assertEquals(
            AboutWalletPartialState.Success(
                AboutWalletUi(
                    activeProfile = "Second",
                    issuers = listOf("https://first.example", "https://second.example"),
                    walletProviderHost = "https://provider.example",
                    newKeys = "text ${R.string.grnetlab_setup_keys_strongbox}",
                    canCheckKeysAgain = true,
                ),
            ),
            about,
        )
    }

    @Test
    fun `each key storage has its own text`() = runTest {
        val texts = (StrongBoxCheckResult.entries + null).map { latest ->
            val check = FakeCheck(KeyProtectionState(strongBoxDeclared = true, latestResult = latest))
            card(interactor(check = check, scope = this).getAboutWallet()).newKeys
        } + card(interactor(check = FakeCheck(notDeclared()), scope = this).getAboutWallet()).newKeys

        assertEquals(texts.distinct(), texts)
    }

    @Test
    fun `a phone without StrongBox is not offered Check again`() = runTest {
        val about = card(interactor(check = FakeCheck(notDeclared()), scope = this).getAboutWallet())

        assertFalse(about.canCheckKeysAgain)
        assertEquals("text ${R.string.grnetlab_setup_keys_tee_no_strongbox}", about.newKeys)
    }

    @Test
    fun `Check again starts the check again and returns the card only once it has finished`() = runTest {
        val check = FakeCheck(passed)
        val interactor = interactor(check = check, scope = this)

        val result = async { interactor.checkKeysAgain() }
        runCurrent()
        assertEquals(listOf(true), check.starts)
        assertFalse(result.isCompleted)

        check.state = KeyProtectionState(strongBoxDeclared = true, latestResult = StrongBoxCheckResult.FAILED)
        check.job.complete()

        assertEquals("text ${R.string.grnetlab_setup_keys_tee_check_failed}", card(result.await()).newKeys)
    }

    @Test
    fun `a card that cannot be read is a failure with its cause, not a crash, and is logged`() = runTest {
        val broken = mock<WalletCoreConfig> {
            on { issuersConfig } doAnswer { throw IllegalStateException("no issuers", IOException("offline")) }
        }
        val log = mock<LogController>()

        val result = interactor(config = broken, check = FakeCheck(passed), log = log, scope = this).getAboutWallet()

        assertTrue(result is AboutWalletPartialState.Failure)
        assertEquals(
            "Something went wrong (IllegalStateException: no issuers)",
            (result as AboutWalletPartialState.Failure).error,
        )
        val line = argumentCaptor<() -> String>().apply { verify(log).e(capture()) }.firstValue()
        assertTrue(line, line.startsWith("grnetlab: the card \"About this wallet\" could not be read"))
        assertTrue(line, "IllegalStateException: no issuers" in line)
        assertTrue(line, "Caused by: java.io.IOException: offline" in line)
    }

    private fun interactor(
        active: ActiveProfile = ActiveProfile.Known(second),
        config: WalletCoreConfig = this.config,
        check: StrongBoxCheck = FakeCheck(passed),
        log: LogController = mock(),
        scope: TestScope? = null,
    ) = SetupInteractorImpl(
        active = active,
        profiles = listOf(first, second),
        walletCoreConfig = config,
        strongBoxCheck = check,
        resourceProvider = resources,
        logController = log,
        switchRoutes = routes,
        dispatcher = StandardTestDispatcher(scope?.testScheduler),
    )

    private fun notDeclared() = KeyProtectionState(strongBoxDeclared = false, latestResult = null)

    private fun card(result: AboutWalletPartialState): AboutWalletUi =
        (result as AboutWalletPartialState.Success).about

    private fun issuer(url: String, order: Int) = VciConfig(
        issuerUrl = url,
        config = OpenId4VciManager.Config(
            clientAuthenticationType = OpenId4VciManager.ClientAuthenticationType.AttestationBased("eudiw-abca"),
            authFlowRedirectionURI = "eudi-openid4ci://authorize",
        ),
        order = order,
    )

    @Test
    fun `the switch's PIN check runs on an unlocked wallet, and back returns to the setup screen`() = runTest {
        assertEquals(
            SwitchRoutePartialState.Success("route to second, locked start false"),
            interactor().getSwitchRoute("second"),
        )
        verifyBlocking(routes) { routeTo("second", lockedStart = false, back = GrnetlabScreens.Setup) }
    }
}

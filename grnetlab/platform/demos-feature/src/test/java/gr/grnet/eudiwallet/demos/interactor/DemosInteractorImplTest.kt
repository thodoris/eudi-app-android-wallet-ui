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

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import eu.europa.ec.uilogic.serializer.UiSerializerImpl
import gr.grnet.eudiwallet.demos.Demo
import gr.grnet.eudiwallet.demos.DemoAction
import gr.grnet.eudiwallet.demos.DemoCatalog
import gr.grnet.eudiwallet.demos.DemoDocument
import gr.grnet.eudiwallet.demos.DemoStep
import gr.grnet.eudiwallet.demos.LocalText
import gr.grnet.eudiwallet.demos.R
import gr.grnet.eudiwallet.demos.WalletDocument
import gr.grnet.eudiwallet.demos.WalletNow
import gr.grnet.eudiwallet.demos.WalletScreen
import gr.grnet.eudiwallet.demos.adapter.WalletState
import gr.grnet.eudiwallet.demos.model.DemoButtonUi
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.model.DemoStepUi
import gr.grnet.eudiwallet.demos.model.DemoTarget
import gr.grnet.eudiwallet.demos.model.DemoUi
import gr.grnet.eudiwallet.demos.model.PreparationUi
import gr.grnet.eudiwallet.demos.navigation.DemoLink
import gr.grnet.eudiwallet.demos.navigation.DemoLinks
import gr.grnet.eudiwallet.demos.navigation.addDocumentRoute
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.ProfileId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.Locale

/** With our real texts, in the language each test sets. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class DemosInteractorImplTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val logController = mock<LogController>()
    private val serializer = UiSerializerImpl()

    private val first = Profile(id = ProfileId("one"), name = "First")
    private val second = Profile(id = ProfileId("two"), name = "Second")
    private val card = DemoDocument(
        type = "card",
        details = setOf("name"),
        name = LocalText("A card", "Μια κάρτα"),
        howToAdd = LocalText("Ask for one", "Ζητήστε μία"),
    )
    private val demo = Demo(
        id = "show-a-card",
        title = LocalText("Show a card", "Δείξτε μια κάρτα"),
        shows = LocalText("It is enough", "Αρκεί"),
        profile = second.id,
        documents = listOf(card),
        steps = listOf(
            DemoStep(LocalText("Ask", "Ζητήστε"), action = DemoAction.OpenPage("https://example.org")),
            DemoStep(LocalText("Share", "Δώστε"), notice = LocalText("Only the card", "Μόνο την κάρτα")),
            DemoStep(LocalText("Look", "Δείτε"), action = DemoAction.OpenScreen(WalletScreen.WHAT_THEY_KNOW)),
        ),
    )

    private class FakeWallet(private val now: () -> WalletNow) : WalletState {
        override suspend fun read(): WalletNow = now()
    }

    private fun interactor(locale: Locale = Locale.UK, now: () -> WalletNow): DemosInteractor {
        val resources = object : ResourceProvider by ResourceProviderImpl(context) {
            override fun getLocale(): Locale = locale
        }
        val links = DemoLinks(
            profilesRoute = "PROFILES",
            linkTo = { DemoLink(title = R.string.grnetlab_demos_title, route = it.name) },
        )
        return DemosInteractorImpl(
            catalog = DemoCatalog(listOf(demo)),
            wallet = FakeWallet(now),
            writer = DemoWriter(ProfileCatalog(listOf(first, second), first), links, serializer, resources),
            resourceProvider = resources,
            logController = logController,
        )
    }

    private suspend fun demoIn(profile: Profile, vararg types: String): DemoUi {
        val interactor = interactor { WalletNow(profile.id, types.map { WalletDocument(it, setOf("name")) }) }
        return (interactor.getDemo("show-a-card") as DemoPartialState.Success).demo
    }

    private fun text(id: Int) = context.getString(id)

    @Test
    fun `a wallet that has all is ready, and the steps are numbered with their buttons`() = runTest {
        assertEquals(
            DemoUi(
                title = "Show a card",
                shows = "It is enough",
                preparations = listOf(
                    PreparationUi(name = "Profile “Second”", status = "Ready", isReady = true),
                    PreparationUi(name = "A card", status = "Ready", isReady = true),
                ),
                steps = listOf(
                    DemoStepUi(
                        text = "1. Ask",
                        notice = null,
                        button = DemoButtonUi("Open the page here", DemoTarget.Page("https://example.org")),
                    ),
                    DemoStepUi(text = "2. Share", notice = "Only the card", button = null),
                    DemoStepUi(
                        text = "3. Look",
                        notice = null,
                        button = DemoButtonUi("Show the wallet to others", DemoTarget.Screen("WHAT_THEY_KNOW")),
                    ),
                ),
            ),
            demoIn(second, "card"),
        )
    }

    @Test
    fun `a missing document leads to upstream's list with that type only`() = runTest {
        assertEquals(
            PreparationUi(
                name = "A card",
                status = "To do",
                isReady = false,
                help = "Ask for one",
                button = DemoButtonUi("Add this document", DemoTarget.Screen(addDocumentRoute("card", serializer))),
            ),
            demoIn(second, "other").preparations.last(),
        )
    }

    /** A document added in another profile would not be there in the demo's. */
    @Test
    fun `in another profile only the profile has a button, even if that one has the document`() = runTest {
        assertEquals(
            listOf(
                PreparationUi(
                    name = "Profile “Second”",
                    status = "To do",
                    isReady = false,
                    help = text(R.string.grnetlab_demos_profile_help),
                    button = DemoButtonUi("Open the profiles", DemoTarget.Screen("PROFILES")),
                ),
                PreparationUi(name = "A card", status = "Profile first", isReady = false),
            ),
            demoIn(first, "card").preparations,
        )
    }

    @Test
    @Config(qualifiers = "el")
    fun `in Greek the demo and our words around it are Greek`() = runTest {
        val interactor = interactor(Locale.forLanguageTag("el-GR")) { WalletNow(second.id, emptyList()) }

        assertEquals(
            listOf(DemoRowUi(id = "show-a-card", title = "Δείξτε μια κάρτα", shows = "Αρκεί")),
            interactor.getDemos(),
        )
        val shown = (interactor.getDemo("show-a-card") as DemoPartialState.Success).demo
        assertEquals(listOf("Προφίλ «Second»", "Μια κάρτα"), shown.preparations.map { it.name })
        assertEquals(listOf("Έτοιμο", "Εκκρεμεί"), shown.preparations.map { it.status })
        assertEquals("1. Ζητήστε", shown.steps.first().text)
    }

    @Test
    fun `a demo this build does not have is not found`() = runTest {
        assertEquals(DemoPartialState.NotFound, interactor { error("not read") }.getDemo("other"))
    }

    @Test
    fun `documents that cannot be read give an error, and the log its cause`() = runTest {
        val result = interactor { throw IOException("disk") }.getDemo("show-a-card")

        assertTrue("$result", (result as DemoPartialState.Failure).error.contains("IOException: disk"))
        verify(logController).e(any<() -> String>())
    }

    @Test
    fun `a page that did not open is named, so that it can be opened elsewhere`() {
        val text = interactor { error("not read") }.pageNotOpened("https://example.org")

        assertTrue(text, text.contains("https://example.org"))
    }
}

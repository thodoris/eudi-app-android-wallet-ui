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

package gr.grnet.eudiwallet.setup.ui.notifications

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.notices.adapter.NoticesState
import gr.grnet.eudiwallet.setup.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class NotificationsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val interactor = FakeNotificationsInteractor(NoticesState.NOT_ALLOWED)
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    /** What Android was asked, and its answer. */
    private val asked = mutableListOf<Any?>()
    private var answer: () -> Boolean = { false }
    private val android = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                asked += input
                check(dispatchResult(requestCode, answer())) { "nobody waits for the answer" }
            }
        }
    }

    @After
    fun after() = store.clear()

    /** The page's own, so that a test can send it to the background and back. */
    private val page = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private fun moveTo(state: Lifecycle.State) = composeRule.runOnUiThread { page.lifecycle.currentState = state }

    private fun showScreen() {
        moveTo(Lifecycle.State.RESUMED)
        val viewModel = NotificationsViewModel(interactor).also { store.put("notifications", it) }
        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides android,
                LocalLifecycleOwner provides page,
            ) {
                NotificationsScreen(navController, viewModel)
            }
        }
        composeRule.waitForIdle()
    }

    private fun node(text: Int) = composeRule.onNodeWithText(application.getString(text))

    private fun tap(text: Int) {
        node(text).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `off, it says what it is for, its limits, and offers to turn on`() {
        showScreen()

        node(R.string.grnetlab_notifications_what).assertIsDisplayed()
        node(R.string.grnetlab_notifications_limits).assertExists()
        node(R.string.grnetlab_notifications_off).assertExists()
        node(R.string.grnetlab_notifications_turn_on).assertExists()
    }

    @Test
    fun `Turn on asks Android, and the page then says that they are on`() {
        answer = {
            interactor.current = NoticesState.ON
            true
        }
        showScreen()

        tap(R.string.grnetlab_notifications_turn_on)

        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), asked)
        node(R.string.grnetlab_notifications_on).assertExists()
        node(R.string.grnetlab_notifications_open_settings).assertExists()
    }

    @Test
    fun `after a first refusal Turn on stays, as Android asks once more`() {
        shadowOf(application.packageManager)
            .setShouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS, true)
        showScreen()

        tap(R.string.grnetlab_notifications_turn_on)

        assertEquals(1, asked.size)
        node(R.string.grnetlab_notifications_turn_on).assertExists()
    }

    @Test
    fun `back from the phone's settings, the page says what was chosen there`() {
        showScreen()
        node(R.string.grnetlab_notifications_off).assertExists()

        moveTo(Lifecycle.State.STARTED)
        interactor.current = NoticesState.ON
        moveTo(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        node(R.string.grnetlab_notifications_on).assertExists()
    }

    @Test
    fun `when Android no longer asks, the button leads to the phone's settings`() {
        showScreen()
        tap(R.string.grnetlab_notifications_turn_on)
        assertEquals("opened only when tapped", null, shadowOf(application).nextStartedActivity)

        tap(R.string.grnetlab_notifications_open_settings)

        assertEquals(1, asked.size)
        val opened = shadowOf(application).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, opened.action)
        assertEquals(application.packageName, opened.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }
}

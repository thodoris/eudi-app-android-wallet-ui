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
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.wrap.ButtonConfig
import eu.europa.ec.uilogic.component.wrap.ButtonType
import eu.europa.ec.uilogic.component.wrap.WrapButton
import gr.grnet.eudiwallet.notices.adapter.NoticesState
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.component.SetupPage

/** What the wallet tells the user of, its limits, whether it is on, and the way to change that. */
@Composable
fun NotificationsScreen(
    navController: NavController,
    viewModel: NotificationsViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var refusedBefore by rememberSaveable { mutableStateOf(false) }
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        viewModel.setEvent(Event.Answered(isAllowed, refusedBefore, isRefusedOnce = activity.wasRefusedOnce()))
    }

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        SetupPage(title = stringResource(R.string.grnetlab_notifications), paddingValues = paddingValues) {
            Text(
                text = stringResource(R.string.grnetlab_notifications_what),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.grnetlab_notifications_limits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.notices?.let { notices ->
                StateAndButton(
                    isOn = notices == NoticesState.ON,
                    canAsk = state.canAsk,
                    onTap = { viewModel.setEvent(Event.ButtonTapped) },
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.AskAndroid -> {
                    refusedBefore = activity.wasRefusedOnce()
                    question.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                Effect.OpenPhoneSettings -> context.openNotificationSettings()
                Effect.Navigation.Pop -> navController.popBackStack()
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.setEvent(Event.Shown)
    }
}

private fun Activity?.wasRefusedOnce(): Boolean =
    this?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true

/** The phone's page of this app's notifications, with each kind of them. */
private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

@Composable
private fun StateAndButton(isOn: Boolean, canAsk: Boolean, onTap: () -> Unit) {
    Text(
        text = stringResource(if (isOn) R.string.grnetlab_notifications_on else R.string.grnetlab_notifications_off),
        style = MaterialTheme.typography.titleMedium,
    )
    WrapButton(
        modifier = Modifier.fillMaxWidth(),
        buttonConfig = ButtonConfig(
            type = if (isOn) ButtonType.SECONDARY else ButtonType.PRIMARY,
            onClick = onTap,
        ),
    ) {
        Text(
            text = stringResource(
                if (canAsk) R.string.grnetlab_notifications_turn_on else R.string.grnetlab_notifications_open_settings,
            ),
        )
    }
}

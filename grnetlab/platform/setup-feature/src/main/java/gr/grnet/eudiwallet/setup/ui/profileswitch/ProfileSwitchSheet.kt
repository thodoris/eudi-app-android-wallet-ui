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

package gr.grnet.eudiwallet.setup.ui.profileswitch

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.wrap.BottomSheetTextDataUi
import eu.europa.ec.uilogic.component.wrap.DialogBottomSheet
import eu.europa.ec.uilogic.component.wrap.WrapModalBottomSheet
import eu.europa.ec.uilogic.component.wrap.rememberWrapModalBottomSheetState
import gr.grnet.eudiwallet.setup.R

/**
 * Asks the user to confirm the switch to [profileName] and says what it deletes, as upstream's
 * reset sheet does (SettingsScreen's ResetWalletSheetContent).
 */
@OptIn(ExperimentalMaterial3Api::class) // upstream's sheet state is Material3's experimental SheetState
@Composable
fun ProfileSwitchSheet(
    profileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    WrapModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberWrapModalBottomSheetState(),
    ) {
        DialogBottomSheet(
            textData = BottomSheetTextDataUi(
                title = stringResource(R.string.grnetlab_switch_sheet_title, profileName),
                message = stringResource(R.string.grnetlab_switch_sheet_message, profileName),
                positiveButtonText = stringResource(R.string.grnetlab_switch_sheet_confirm),
                negativeButtonText = stringResource(R.string.grnetlab_switch_sheet_cancel),
                isPositiveButtonWarning = true,
            ),
            leadingIcon = AppIcons.DeleteFilled,
            leadingIconTint = MaterialTheme.colorScheme.error,
            onPositiveClick = onConfirm,
            onNegativeClick = onDismiss,
        )
    }
}

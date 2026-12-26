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

package gr.grnet.eudiwallet.setup.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.europa.ec.resourceslogic.theme.values.success
import eu.europa.ec.resourceslogic.theme.values.warning
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.WrapIcon
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerMark
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi

/** The answers of the open profile's [servers], under its row, and what the check does not cover. */
@Composable
internal fun ServerAnswers(servers: List<ServerUi>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SPACING_MEDIUM.dp, end = SPACING_MEDIUM.dp, bottom = SPACING_MEDIUM.dp),
        verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
    ) {
        servers.forEach { ServerRow(it) }
        Text(
            text = stringResource(R.string.grnetlab_check_not_checked),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ServerRow(server: ServerUi) {
    Row(horizontalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp)) {
        WrapIcon(iconData = server.mark.icon, customTint = server.mark.tint)
        Column {
            Text(
                text = server.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                // A screen reader says each answer when it comes.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                text = server.answer,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val ServerMark.icon: IconDataUi
    get() = when (this) {
        ServerMark.ASKING -> AppIcons.ClockTimer
        ServerMark.GOOD -> AppIcons.Check
        ServerMark.UNKNOWN -> AppIcons.Warning
        ServerMark.BAD -> AppIcons.Error
    }

private val ServerMark.tint: Color
    @Composable get() = when (this) {
        ServerMark.ASKING -> MaterialTheme.colorScheme.onSurfaceVariant
        ServerMark.GOOD -> MaterialTheme.colorScheme.success
        ServerMark.UNKNOWN -> MaterialTheme.colorScheme.warning
        ServerMark.BAD -> MaterialTheme.colorScheme.error
    }

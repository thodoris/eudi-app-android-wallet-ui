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

package gr.grnet.eudiwallet.setup.ui.component

import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemLeadingContentDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemSupportingContentDataUi
import eu.europa.ec.uilogic.component.ListItemTrailingContentDataUi

/** A row of [MenuList], and what a tap on it does. */
internal data class MenuEntry(val data: ListItemDataUi, val onClick: () -> Unit)

/** A row that leads to another screen, as its arrow says; [note] says more, or what is set now. */
internal fun menuRowData(id: String, title: String, note: String?, icon: IconDataUi) = ListItemDataUi(
    itemId = id,
    mainContentData = ListItemMainContentDataUi.Text(text = title),
    supportingContentData = note?.let(::noteOf),
    leadingContentData = ListItemLeadingContentDataUi.Icon(iconData = icon),
    trailingContentData = ListItemTrailingContentDataUi.Icon(iconData = AppIcons.KeyboardArrowRight),
)

/** The smaller text under a row's title, whole: upstream cuts it after one line unless told otherwise. */
internal fun noteOf(text: String) = ListItemSupportingContentDataUi.Text(text = text, maxLines = Int.MAX_VALUE)
